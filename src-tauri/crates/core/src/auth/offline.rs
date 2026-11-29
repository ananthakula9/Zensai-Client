//! Offline-Konten: nur ein Spielername, keine Anmeldung.
//!
//! Die UUID entsteht wie bei allen gängigen Launchern als UUID v3 (MD5) über
//! `"OfflinePlayer:<name>"`. Damit bleiben Spielerdaten, Welten und Inventare auf
//! Offline-Servern stabil, solange der Name gleich bleibt. MD5 ist hier reine
//! Namens-Abbildung, keine Sicherheitsfunktion.

/// Länge des Namens, die Minecraft akzeptiert.
const MIN_LEN: usize = 3;
const MAX_LEN: usize = 16;

/// Ist das ein Name, den ein Offline-Konto tragen darf (3–16 Zeichen, `A–Z a–z 0–9 _`)?
pub fn valid_username(name: &str) -> bool {
    (MIN_LEN..=MAX_LEN).contains(&name.len())
        && name.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'_')
}

/// UUID eines Offline-Kontos: 32 Hex-Zeichen, keine Bindestriche.
pub fn offline_uuid(name: &str) -> String {
    let mut digest = md5(format!("OfflinePlayer:{name}").as_bytes());
    // RFC 4122: Version 3 (namensbasiert, MD5) und die Variante 10xx.
    digest[6] = (digest[6] & 0x0f) | 0x30;
    digest[8] = (digest[8] & 0x3f) | 0x80;
    digest.iter().map(|b| format!("{b:02x}")).collect()
}

/// MD5 nach RFC 1321 (nur zum Ableiten der UUID – nicht für Sicherheit gedacht).
fn md5(input: &[u8]) -> [u8; 16] {
    const S: [u32; 64] = [
        7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 5, 9, 14, 20, 5, 9, 14, 20, 5,
        9, 14, 20, 5, 9, 14, 20, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 6, 10,
        15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
    ];
    // K[i] = floor(|sin(i + 1)| * 2^32) – die Tabelle aus RFC 1321.
    const K: [u32; 64] = [
        0xd76a_a478, 0xe8c7_b756, 0x2420_70db, 0xc1bd_ceee, 0xf57c_0faf, 0x4787_c62a, 0xa830_4613,
        0xfd46_9501, 0x6980_98d8, 0x8b44_f7af, 0xffff_5bb1, 0x895c_d7be, 0x6b90_1122, 0xfd98_7193,
        0xa679_438e, 0x49b4_0821, 0xf61e_2562, 0xc040_b340, 0x265e_5a51, 0xe9b6_c7aa, 0xd62f_105d,
        0x0244_1453, 0xd8a1_e681, 0xe7d3_fbc8, 0x21e1_cde6, 0xc337_07d6, 0xf4d5_0d87, 0x455a_14ed,
        0xa9e3_e905, 0xfcef_a3f8, 0x676f_02d9, 0x8d2a_4c8a, 0xfffa_3942, 0x8771_f681, 0x6d9d_6122,
        0xfde5_380c, 0xa4be_ea44, 0x4bde_cfa9, 0xf6bb_4b60, 0xbebf_bc70, 0x289b_7ec6, 0xeaa1_27fa,
        0xd4ef_3085, 0x0488_1d05, 0xd9d4_d039, 0xe6db_99e5, 0x1fa2_7cf8, 0xc4ac_5665, 0xf429_2244,
        0x432a_ff97, 0xab94_23a7, 0xfc93_a039, 0x655b_59c3, 0x8f0c_cc92, 0xffef_f47d, 0x8584_5dd1,
        0x6fa8_7e4f, 0xfe2c_e6e0, 0xa301_4314, 0x4e08_11a1, 0xf753_7e82, 0xbd3a_f235, 0x2ad7_d2bb,
        0xeb86_d391,
    ];

    let mut state = [0x6745_2301u32, 0xefcd_ab89, 0x98ba_dcfe, 0x1032_5476];

    // Nachricht mit 0x80, Nullen und der Bitlänge (little endian) auffüllen.
    let mut message = input.to_vec();
    let bit_len = (input.len() as u64).wrapping_mul(8);
    message.push(0x80);
    while message.len() % 64 != 56 {
        message.push(0);
    }
    message.extend_from_slice(&bit_len.to_le_bytes());

    // Auffüllen oben macht die Länge zu einem Vielfachen von 64.
    for start in (0..message.len()).step_by(64) {
        let chunk = &message[start..start + 64];
        let mut m = [0u32; 16];
        for (i, word) in m.iter_mut().enumerate() {
            *word = u32::from_le_bytes([chunk[i * 4], chunk[i * 4 + 1], chunk[i * 4 + 2], chunk[i * 4 + 3]]);
        }
        let (mut a, mut b, mut c, mut d) = (state[0], state[1], state[2], state[3]);
        for i in 0..64 {
            let (f, g) = match i {
                0..=15 => ((b & c) | (!b & d), i),
                16..=31 => ((d & b) | (!d & c), (5 * i + 1) % 16),
                32..=47 => (b ^ c ^ d, (3 * i + 5) % 16),
                _ => (c ^ (b | !d), (7 * i) % 16),
            };
            let sum = a
                .wrapping_add(f)
                .wrapping_add(K[i])
                .wrapping_add(m[g]);
            let rotated = sum.rotate_left(S[i]);
            a = d;
            d = c;
            c = b;
            b = b.wrapping_add(rotated);
        }
        state[0] = state[0].wrapping_add(a);
        state[1] = state[1].wrapping_add(b);
        state[2] = state[2].wrapping_add(c);
        state[3] = state[3].wrapping_add(d);
    }

    let mut out = [0u8; 16];
    for (i, word) in state.iter().enumerate() {
        out[i * 4..i * 4 + 4].copy_from_slice(&word.to_le_bytes());
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn hex(digest: [u8; 16]) -> String {
        digest.iter().map(|b| format!("{b:02x}")).collect()
    }

    #[test]
    fn md5_matches_the_rfc_vectors() {
        assert_eq!(hex(md5(b"")), "d41d8cd98f00b204e9800998ecf8427e");
        assert_eq!(hex(md5(b"abc")), "900150983cd24fb0d6963f7d28e17f72");
        assert_eq!(hex(md5(b"The quick brown fox jumps over the lazy dog")), "9e107d9d372bb6826bd81d3542a419d6");
        // Länger als ein Block (64 Byte) und krumm – prüft Padding und Bitlänge.
        assert_eq!(hex(md5(&[b'a'; 200])), "887f30b43b2867f4a9accceee7d16e6c");
    }

    #[test]
    fn offline_uuids_match_the_usual_launcher_format() {
        assert_eq!(offline_uuid("Notch"), "b50ad385829d3141a2167e7d7539ba7f");
        assert_eq!(offline_uuid("Steve"), "5627dd98e6be3c21b8a8e92344183641");
        assert_eq!(offline_uuid("Alex"), "36532b5ec4423dbba24cc7e55d0f979a");
        // Version 3 und RFC-Variante stecken in den Bytes 6 und 8.
        let uuid = offline_uuid("Zensai");
        assert_eq!(uuid.len(), 32);
        assert_eq!(&uuid[12..13], "3");
        assert!(matches!(&uuid[16..17], "8" | "9" | "a" | "b"));
    }

    #[test]
    fn usernames_are_checked() {
        assert!(valid_username("Steve"));
        assert!(valid_username("a_b_c"));
        assert!(!valid_username("ab"));
        assert!(!valid_username(&"a".repeat(17)));
        assert!(!valid_username("Ste ve"));
        assert!(!valid_username("Nö"));
    }
}
