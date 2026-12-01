package dev.hdytrfli.onigiri.models

/** The refresh modes offered by Jellyfin's refresh-metadata dialog. */
enum class MetadataRefreshOption {
    /** Scan for new and updated files (Jellyfin's `Default` refresh mode). */
    SCAN,

    /** Search for missing metadata, keeping what is already there. */
    MISSING,

    /** Replace all existing metadata. */
    ALL,
}
