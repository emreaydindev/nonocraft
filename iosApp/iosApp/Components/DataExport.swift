import Foundation

/// Writes the player's data export to a temporary file for the share sheet.
enum DataExport {
    static func file(named name: String, json: String) -> URL? {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent(name)
        do {
            try Data(json.utf8).write(to: url, options: [.atomic, .completeFileProtection])
            return url
        } catch {
            return nil
        }
    }
}
