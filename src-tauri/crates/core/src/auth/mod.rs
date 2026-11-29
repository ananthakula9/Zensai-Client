//! Account-Verwaltung: mehrere Microsoft- und Offline-Konten, eines ist aktiv.

pub mod crypto;
pub mod microsoft;
pub mod offline;

use std::sync::Arc;

use chrono::{DateTime, Utc};
use serde::{Deserialize, Serialize};
use tokio::sync::{Mutex, Notify};

use crate::launch::Session;
use crate::paths::Paths;
use crate::{Error, Result, fsutil};
pub use microsoft::DeviceCode;
use microsoft::{MinecraftSession, MsTokens};

/// Minecraft-Tokens gelten 24 h; mit diesem Puffer wird vorher erneuert.
const REFRESH_MARGIN_SECS: i64 = 10 * 60;

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct StoredAccount {
    /// Minecraft-UUID ohne Bindestriche.
    id: String,
    name: String,
    skin_url: Option<String>,
    /// Microsoft-Konto oder Offline-Konto; fehlt in älteren Dateien → Microsoft.
    #[serde(default)]
    account_type: AccountType,
    #[serde(default)]
    xuid: String,
    /// DPAPI-verschlüsselt, siehe [`crypto`]. Offline-Konten haben keinen Token.
    #[serde(default)]
    refresh_token: String,
    #[serde(default)]
    access_token: String,
    #[serde(default = "Utc::now")]
    access_expires_at: DateTime<Utc>,
    added_at: DateTime<Utc>,
}

/// Art des Kontos. Offline-Konten haben nur einen Namen: kein Token, keine Anmeldung.
#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum AccountType {
    #[default]
    Microsoft,
    Offline,
}

#[derive(Debug, Default, Serialize, Deserialize)]
struct AccountsFile {
    active: Option<String>,
    #[serde(default)]
    accounts: Vec<StoredAccount>,
}

/// Was das Frontend sieht – ohne Tokens.
#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Account {
    pub id: String,
    pub name: String,
    pub skin_url: Option<String>,
    pub account_type: AccountType,
    pub active: bool,
    pub added_at: DateTime<Utc>,
}

pub struct AccountStore {
    paths: Paths,
    http: reqwest::Client,
    file_lock: Mutex<()>,
    /// Es läuft höchstens ein Login; `notify` bricht ihn ab.
    login: Mutex<Option<Arc<Notify>>>,
}

impl AccountStore {
    pub fn new(paths: Paths, http: reqwest::Client) -> Self {
        Self { paths, http, file_lock: Mutex::new(()), login: Mutex::new(None) }
    }

    async fn read(&self) -> Result<AccountsFile> {
        match fsutil::read_json(&self.paths.accounts_file()).await {
            Ok(file) => Ok(file.unwrap_or_default()),
            Err(Error::Json { .. }) => {
                tracing::warn!("accounts.json ist beschädigt – Accounts müssen neu angemeldet werden");
                fsutil::set_aside_corrupt(&self.paths.accounts_file()).await;
                Ok(AccountsFile::default())
            }
            Err(e) => Err(e),
        }
    }

    async fn write(&self, file: &AccountsFile) -> Result<()> {
        fsutil::write_json(&self.paths.accounts_file(), file).await
    }

    pub async fn list(&self) -> Result<Vec<Account>> {
        let file = self.read().await?;
        Ok(file
            .accounts
            .iter()
            .map(|a| Account {
                id: a.id.clone(),
                name: a.name.clone(),
                skin_url: a.skin_url.clone(),
                account_type: a.account_type,
                active: file.active.as_deref() == Some(a.id.as_str()),
                added_at: a.added_at,
            })
            .collect())
    }

    pub async fn set_active(&self, id: &str) -> Result<()> {
        let _guard = self.file_lock.lock().await;
        let mut file = self.read().await?;
        if !file.accounts.iter().any(|a| a.id == id) {
            return Err(Error::auth(crate::msg!("auth.accountMissing", "Dieser Account existiert nicht mehr.")));
        }
        file.active = Some(id.to_owned());
        self.write(&file).await
    }

    /// Merkt sich die aktuelle Skin-Textur (nach einem Skin-Wechsel).
    /// Unbekannte Accounts werden still übergangen.
    pub async fn set_skin_url(&self, id: &str, url: &str) -> Result<()> {
        let _guard = self.file_lock.lock().await;
        let mut file = self.read().await?;
        let Some(account) = file.accounts.iter_mut().find(|a| a.id == id) else { return Ok(()) };
        if account.skin_url.as_deref() == Some(url) {
            return Ok(());
        }
        account.skin_url = Some(url.to_owned());
        self.write(&file).await
    }

    pub async fn remove(&self, id: &str) -> Result<()> {
        let _guard = self.file_lock.lock().await;
        let mut file = self.read().await?;
        file.accounts.retain(|a| a.id != id);
        if file.active.as_deref() == Some(id) {
            file.active = file.accounts.first().map(|a| a.id.clone());
        }
        self.write(&file).await
    }

    /// Legt ein Offline-Konto an (nur ein Name, keine Anmeldung) und macht es aktiv.
    ///
    /// Die UUID ist deterministisch (UUID v3 über `"OfflinePlayer:<name>"`), damit
    /// Spielerdaten und Inventare auf Offline-Servern stabil bleiben. Ein Konto mit
    /// demselben Namen (ohne Rücksicht auf Groß-/Kleinschreibung) wird wiederverwendet.
    pub async fn add_offline(&self, name: &str) -> Result<Account> {
        let name = name.trim();
        if !offline::valid_username(name) {
            return Err(Error::auth(crate::msg!(
                "auth.offlineNameInvalid",
                "Der Name muss 3 bis 16 Zeichen haben: Buchstaben, Zahlen und _."
            )));
        }
        let _guard = self.file_lock.lock().await;
        let mut file = self.read().await?;

        let existing = file
            .accounts
            .iter()
            .find(|a| a.account_type == AccountType::Offline && a.name.eq_ignore_ascii_case(name))
            .map(|a| a.id.clone());
        let id = match existing {
            Some(id) => id,
            None => {
                let id = offline::offline_uuid(name);
                let added_at = file
                    .accounts
                    .iter()
                    .find(|a| a.id == id)
                    .map_or_else(Utc::now, |a| a.added_at);
                let stored = StoredAccount {
                    id: id.clone(),
                    name: name.to_owned(),
                    skin_url: None,
                    account_type: AccountType::Offline,
                    xuid: String::new(),
                    refresh_token: String::new(),
                    access_token: String::new(),
                    access_expires_at: Utc::now(),
                    added_at,
                };
                file.accounts.retain(|a| a.id != stored.id);
                file.accounts.push(stored);
                id
            }
        };
        file.active = Some(id.clone());
        self.write(&file).await?;

        let account = file
            .accounts
            .iter()
            .find(|a| a.id == id)
            .expect("eben angelegt oder gefunden");
        Ok(Account {
            id: account.id.clone(),
            name: account.name.clone(),
            skin_url: account.skin_url.clone(),
            account_type: account.account_type,
            active: true,
            added_at: account.added_at,
        })
    }

    /// Login im Browser (Auth-Code + PKCE über Loopback); der neue Account wird aktiv.
    pub async fn login_browser(&self, open_url: &(dyn Fn(&str) + Sync)) -> Result<Account> {
        self.login_browser_as(open_url, true).await
    }

    /// Wie [`Self::login_browser`]; `make_active = false` lässt den aktiven Account
    /// des Launchers unverändert (Konto aus dem Spiel hinzugefügt).
    pub async fn login_browser_as(&self, open_url: &(dyn Fn(&str) + Sync), make_active: bool) -> Result<Account> {
        let cancel = self.begin_login().await?;
        let result = tokio::select! {
            r = async {
                let tokens = microsoft::browser_login(&self.http, open_url).await?;
                self.finish_login(tokens, make_active).await
            } => r,
            () = cancel.notified() => Err(Error::Cancelled),
        };
        self.end_login().await;
        result
    }

    /// Login per Device-Code; `on_code` bekommt den Code zum Anzeigen.
    pub async fn login_device_code(&self, on_code: &(dyn Fn(&DeviceCode) + Sync)) -> Result<Account> {
        let cancel = self.begin_login().await?;
        let result = tokio::select! {
            r = async {
                let code = microsoft::device_code_start(&self.http).await?;
                on_code(&code);
                let tokens = microsoft::device_code_poll(&self.http, &code).await?;
                self.finish_login(tokens, true).await
            } => r,
            () = cancel.notified() => Err(Error::Cancelled),
        };
        self.end_login().await;
        result
    }

    pub async fn cancel_login(&self) {
        if let Some(notify) = self.login.lock().await.as_ref() {
            notify.notify_one();
        }
    }

    async fn begin_login(&self) -> Result<Arc<Notify>> {
        let mut slot = self.login.lock().await;
        if slot.is_some() {
            return Err(Error::auth(crate::msg!("auth.loginInProgress", "Es läuft bereits eine Anmeldung.")));
        }
        let notify = Arc::new(Notify::new());
        *slot = Some(notify.clone());
        Ok(notify)
    }

    async fn end_login(&self) {
        *self.login.lock().await = None;
    }

    async fn finish_login(&self, tokens: MsTokens, make_active: bool) -> Result<Account> {
        // Xbox/Minecraft-Anmeldung kann noch in den Hintergrund fallen (Browser vorn): Netzfehler wiederholen.
        let session = microsoft::retry_offline(std::time::Duration::from_secs(120), std::time::Duration::from_secs(3), || {
            microsoft::minecraft_login(&self.http, &tokens.access_token)
        })
        .await?;
        let (stored, active) = self.upsert_as(&tokens, &session, make_active).await?;
        Ok(Account {
            id: stored.id,
            name: stored.name,
            skin_url: stored.skin_url,
            account_type: stored.account_type,
            active,
            added_at: stored.added_at,
        })
    }

    async fn set_refresh_token(&self, id: &str, refresh_token: &str) -> Result<()> {
        let _guard = self.file_lock.lock().await;
        let mut file = self.read().await?;
        let Some(account) = file.accounts.iter_mut().find(|a| a.id == id) else { return Ok(()) };
        account.refresh_token = crypto::protect(refresh_token)?;
        self.write(&file).await
    }

    async fn upsert(&self, tokens: &MsTokens, session: &MinecraftSession, make_active: bool) -> Result<StoredAccount> {
        Ok(self.upsert_as(tokens, session, make_active).await?.0)
    }

    /// Speichert den Account; liefert ihn und ob er danach der aktive ist.
    async fn upsert_as(
        &self,
        tokens: &MsTokens,
        session: &MinecraftSession,
        make_active: bool,
    ) -> Result<(StoredAccount, bool)> {
        let _guard = self.file_lock.lock().await;
        let mut file = self.read().await?;
        let added_at =
            file.accounts.iter().find(|a| a.id == session.uuid).map_or_else(Utc::now, |a| a.added_at);

        let stored = StoredAccount {
            id: session.uuid.clone(),
            name: session.name.clone(),
            skin_url: session.skin_url.clone(),
            account_type: AccountType::Microsoft,
            xuid: session.xuid.clone(),
            refresh_token: crypto::protect(&tokens.refresh_token)?,
            access_token: crypto::protect(&session.access_token)?,
            access_expires_at: session.expires_at,
            added_at,
        };
        file.accounts.retain(|a| a.id != stored.id);
        file.accounts.push(stored.clone());
        if make_active || file.active.is_none() {
            file.active = Some(stored.id.clone());
        }
        let active = file.active.as_deref() == Some(stored.id.as_str());
        self.write(&file).await?;
        Ok((stored, active))
    }

    /// Spielsitzung für den aktiven Account; erneuert abgelaufene Tokens.
    /// `Ok(None)`, wenn niemand angemeldet ist.
    pub async fn active_session(&self) -> Result<Option<Session>> {
        let file = self.read().await?;
        let Some(id) = file.active.clone() else { return Ok(None) };
        self.session_for(&id, false).await
    }

    /// ID des aktiven Accounts (ohne Tokens anzufassen).
    pub async fn active_id(&self) -> Result<Option<String>> {
        let file = self.read().await?;
        Ok(file.active.filter(|id| file.accounts.iter().any(|a| &a.id == id)))
    }

    /// Ob ein Account ein Offline-Konto ist – solche Konten haben keine
    /// Zensai-Dienste (Freunde, Chat, Umhänge), weil es kein Mojang-Token gibt.
    pub async fn is_offline(&self, id: &str) -> Result<bool> {
        let file = self.read().await?;
        Ok(file
            .accounts
            .iter()
            .find(|a| a.id == id)
            .is_some_and(|a| a.account_type == AccountType::Offline))
    }

    /// Spielsitzung für einen bestimmten Account; erneuert abgelaufene Tokens.
    /// `force_refresh` erneuert auch ein noch gültiges Token (z. B. wenn Mojang
    /// es abgelehnt hat). `Ok(None)`, wenn es den Account nicht (mehr) gibt.
    pub async fn session_for(&self, id: &str, force_refresh: bool) -> Result<Option<Session>> {
        let file = self.read().await?;
        let Some(account) = file.accounts.iter().find(|a| a.id == id) else {
            return Ok(None);
        };

        // Offline-Konto: kein Token, kein Netzzugriff – die Sitzung steht sofort.
        if account.account_type == AccountType::Offline {
            return Ok(Some(Session {
                player_name: account.name.clone(),
                uuid: account.id.clone(),
                access_token: "0".into(),
                xuid: String::new(),
                demo: false,
                offline: true,
            }));
        }

        let fresh = account.access_expires_at - Utc::now() > chrono::Duration::seconds(REFRESH_MARGIN_SECS);
        if fresh && !force_refresh {
            return Ok(Some(Session {
                player_name: account.name.clone(),
                uuid: account.id.clone(),
                access_token: crypto::unprotect(&account.access_token)?,
                xuid: account.xuid.clone(),
                demo: false,
                offline: false,
            }));
        }

        tracing::info!("Erneuere Sitzung für {}", account.name);
        let refresh_token = crypto::unprotect(&account.refresh_token)?;
        // Microsoft rotiert Refresh-Tokens – das neue muss gespeichert werden.
        let renewed = async {
            let tokens = microsoft::refresh(&self.http, &refresh_token).await?;
            // Sofort sichern: Scheitert die Xbox-Anmeldung danach, gilt das alte Refresh-Token schon nicht mehr.
            if let Err(e) = self.set_refresh_token(&account.id, &tokens.refresh_token).await {
                tracing::warn!("Neues Refresh-Token konnte nicht gespeichert werden: {e}");
            }
            let session = microsoft::minecraft_login(&self.http, &tokens.access_token).await?;
            Ok::<_, Error>((tokens, session))
        }
        .await;
        let (tokens, session) = match renewed {
            Ok(pair) => pair,
            // Kein Internet oder Dienst gestört: mit dem alten Token weiterspielen (Einzelspieler
            // klappt, Server lehnen es dann selbst ab) statt den Start zu blockieren.
            Err(e) if !is_rejection(&e) => {
                tracing::warn!("Sitzung konnte nicht erneuert werden – nutze vorhandenes Token: {e}");
                return Ok(Some(Session {
                    player_name: account.name.clone(),
                    uuid: account.id.clone(),
                    access_token: crypto::unprotect(&account.access_token)?,
                    xuid: account.xuid.clone(),
                    demo: false,
                    offline: false,
                }));
            }
            Err(e) => return Err(e),
        };
        if session.uuid != account.id {
            return Err(Error::auth(crate::msg!("auth.accountMismatch", "Die Anmeldung gehört zu einem anderen Account – bitte erneut anmelden.")));
        }
        self.upsert(&tokens, &session, false).await?;

        Ok(Some(Session {
            player_name: session.name,
            uuid: session.uuid,
            access_token: session.access_token,
            xuid: session.xuid,
            demo: false,
            offline: false,
        }))
    }
}

/// Ausdrücklich abgelehnt (Refresh-Token ungültig, Xbox/XSTS, kein Spielbesitz) – alles andere ist vorübergehend.
fn is_rejection(e: &Error) -> bool {
    matches!(e, Error::Auth(_) | Error::AuthNotApproved)
}

#[cfg(test)]
mod tests {
    use super::*;

    async fn store() -> (tempfile::TempDir, AccountStore) {
        let dir = tempfile::tempdir().unwrap();
        let paths = Paths::new(dir.path());
        paths.ensure().await.unwrap();
        (dir, AccountStore::new(paths, reqwest::Client::new()))
    }

    fn session(uuid: &str, name: &str, expires_in_secs: i64) -> MinecraftSession {
        MinecraftSession {
            access_token: format!("mc-token-{name}"),
            expires_at: Utc::now() + chrono::Duration::seconds(expires_in_secs),
            uuid: uuid.into(),
            name: name.into(),
            skin_url: None,
            xuid: "1".into(),
        }
    }

    fn tokens(name: &str) -> MsTokens {
        MsTokens { access_token: "ms".into(), refresh_token: format!("refresh-{name}") }
    }

    #[tokio::test]
    async fn multiple_accounts_and_active_switching() {
        let (dir, store) = store().await;
        let (a, b) = ("a".repeat(32), "b".repeat(32));

        store.upsert(&tokens("Alex"), &session(&a, "Alex", 3600), true).await.unwrap();
        store.upsert(&tokens("Steve"), &session(&b, "Steve", 3600), true).await.unwrap();

        let list = store.list().await.unwrap();
        assert_eq!(list.len(), 2);
        assert!(list.iter().find(|x| x.name == "Steve").unwrap().active);

        store.set_active(&a).await.unwrap();
        let s = store.active_session().await.unwrap().unwrap();
        assert_eq!((s.player_name.as_str(), s.access_token.as_str()), ("Alex", "mc-token-Alex"));

        // Erneuter Login desselben Accounts erzeugt kein Duplikat.
        store.upsert(&tokens("Alex"), &session(&a, "Alex2", 3600), false).await.unwrap();
        assert_eq!(store.list().await.unwrap().len(), 2);

        // Aktiven Account entfernen → ein anderer rückt nach.
        store.remove(&a).await.unwrap();
        let list = store.list().await.unwrap();
        assert_eq!(list.len(), 1);
        assert!(list[0].active);

        assert!(store.set_active("gibt-es-nicht").await.is_err());

        // Tokens stehen nicht im Klartext auf der Platte.
        let raw = tokio::fs::read_to_string(dir.path().join("accounts.json")).await.unwrap();
        assert!(!raw.contains("mc-token") && !raw.contains("refresh-Steve"));
    }

    #[tokio::test]
    async fn no_account_means_no_session() {
        let (_dir, store) = store().await;
        assert!(store.active_session().await.unwrap().is_none());
    }

    #[tokio::test]
    async fn only_one_login_at_a_time_and_cancel_works() {
        let (_dir, store) = store().await;
        let store = Arc::new(store);

        let first = store.begin_login().await.unwrap();
        assert!(store.begin_login().await.is_err());
        store.cancel_login().await;
        // `notify_one` speichert ein Permit – der wartende Login sieht den Abbruch sofort.
        tokio::time::timeout(std::time::Duration::from_secs(1), first.notified()).await.unwrap();
        store.end_login().await;
        assert!(store.begin_login().await.is_ok());
    }

    #[tokio::test]
    async fn broken_accounts_file_is_kept_aside() {
        let (dir, store) = store().await;
        std::fs::write(dir.path().join("accounts.json"), b"{ kaputt").unwrap();
        assert!(store.list().await.unwrap().is_empty());
        let kept = std::fs::read_dir(dir.path())
            .unwrap()
            .flatten()
            .any(|e| e.file_name().to_string_lossy().starts_with("accounts.json.corrupt-"));
        assert!(kept);
        assert!(!dir.path().join("accounts.json").exists());
    }

    #[test]
    fn only_explicit_rejections_block_the_offline_fallback() {
        assert!(is_rejection(&Error::AuthNotApproved));
        assert!(is_rejection(&Error::auth(crate::msg!("auth.sessionExpired", "abgelaufen"))));
        assert!(!is_rejection(&Error::Internal("x".into())));
    }
}
