/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

mod qrc;
mod ttml;

pub use qrc::{QrcParsedLine, QrcParsedWord};
pub use ttml::{
    TtmlAgent, TtmlAgentType, TtmlDocument, TtmlLine, TtmlParseError, TtmlParsedLine,
    TtmlParsedWord, TtmlSegment, TtmlTimeRange, TtmlTimingMode, TtmlTrack,
};

uniffi::setup_scaffolding!();

#[uniffi::export]
pub fn is_qrc(content: String) -> bool {
    qrc::is_qrc(&content)
}

#[uniffi::export]
pub fn has_qrc_word_timings(content: String) -> bool {
    qrc::has_word_timings(&content)
}

#[uniffi::export]
pub fn parse_qrc(content: String) -> Vec<QrcParsedLine> {
    qrc::parse_qrc(&content)
}

#[uniffi::export]
pub fn parse_ttml_document(ttml: String) -> Result<TtmlDocument, TtmlParseError> {
    ttml::parse_ttml_document(&ttml)
}

#[uniffi::export]
pub fn parse_ttml_lines(ttml: String) -> Vec<TtmlParsedLine> {
    ttml::parse_ttml_lines(&ttml)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_basic_ttml_and_words() {
        let xml = r#"<?xml version="1.0" encoding="utf-8"?>
<tt xmlns="http://www.w3.org/ns/ttml" ttm:agent="v1">
  <body>
    <div>
      <p begin="00:00:01.000" end="00:00:05.000">
        <span begin="00:00:01.000" end="00:00:02.000">mi</span>
        <span begin="00:00:02.000" end="00:00:03.000">ne,</span>
      </p>
    </div>
  </body>
</tt>"#;

        let doc = parse_ttml_document(xml.to_string()).expect("should parse TTML");
        assert_eq!(doc.timing_mode, TtmlTimingMode::Word);
        assert_eq!(doc.lines.len(), 1);
        assert_eq!(doc.lines[0].timing.start_ms, 1000);
        assert_eq!(doc.lines[0].timing.end_ms, 5000);

        let lines = parse_ttml_lines(xml.to_string());
        assert_eq!(lines.len(), 1);
        assert_eq!(lines[0].words.len(), 2);
        assert_eq!(lines[0].words[0].text, "mi");
        assert_eq!(lines[0].words[1].text, "ne,");
    }

    #[test]
    fn rejects_unsafe_doctype() {
        let xml = r#"<!DOCTYPE tt SYSTEM "http://example.com/test.dtd"><tt/>"#;
        let err = parse_ttml_document(xml.to_string()).unwrap_err();
        assert!(matches!(err, TtmlParseError::UnsafeXml));
    }

    #[test]
    fn parses_qrc_with_singer_and_words() {
        let qrc = "[ti:Test]\n[1000,2000]A(1000,500)li(1500,500)ce:(2000,100)Hello (2100,400)world(2500,500)";
        assert!(is_qrc(qrc.to_string()));
        assert!(has_qrc_word_timings(qrc.to_string()));
        let lines = parse_qrc(qrc.to_string());
        assert_eq!(lines.len(), 1);
        assert_eq!(lines[0].agent.as_deref(), Some("v1"));
        assert_eq!(lines[0].agent_name.as_deref(), Some("Alice"));
        assert_eq!(lines[0].text, "Hello world");
        assert_eq!(lines[0].words.len(), 2);
    }
}
