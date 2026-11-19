import Foundation

/// Centralized configuration for the Supabase backend.
/// Values are populated from Info.plist / build configuration (.xcconfig)
/// or from environment definitions.
enum SupabaseConfig {
    /// The Supabase Project URL (e.g. "https://xyzcompany.supabase.co")
    static var projectURLString: String {
        if let plistVal = Bundle.main.object(forInfoDictionaryKey: "SUPABASE_URL") as? String,
           !plistVal.isEmpty,
           !plistVal.contains("YOUR_PROJECT_ID") {
            return plistVal
        }
        return defaultProjectURL
    }

    /// The Supabase anonymous public API key ("anon key")
    static var anonKey: String {
        if let plistVal = Bundle.main.object(forInfoDictionaryKey: "SUPABASE_ANON_KEY") as? String,
           !plistVal.isEmpty,
           !plistVal.contains("YOUR_SUPABASE_ANON_KEY") {
            return plistVal
        }
        return defaultAnonKey
    }

    /// Development / fallback configuration values
    static let defaultProjectURL = "https://aadrhbgtuciapaalyvtw.supabase.co"
    static let defaultAnonKey = "sb_publishable_DUTRcW4jmZQx0CGhD711Dw_KchQg6xE"

    /// Checks if valid Supabase credentials have been configured
    static var isConfigured: Bool {
        let url = projectURLString
        let key = anonKey
        return !url.isEmpty &&
               !key.isEmpty &&
               !url.contains("YOUR_PROJECT_ID") &&
               !key.contains("YOUR_SUPABASE_ANON_KEY")
    }

    /// Resolved URL object
    static var projectURL: URL? {
        URL(string: projectURLString)
    }
}
