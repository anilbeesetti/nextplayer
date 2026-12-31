package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ApplicationPreferences(
    val sortBy: Sort.By = Sort.By.TITLE,
    val sortOrder: Sort.Order = Sort.Order.ASCENDING,
    val themeConfig: ThemeConfig = ThemeConfig.SYSTEM,
    val useHighContrastDarkTheme: Boolean = false,
    val useDynamicColors: Boolean = true,
    val markLastPlayedMedia: Boolean = true,
    val isHistoryPaused: Boolean = false,
    val includeNetworkWatchHistory: Boolean = true,
    val excludeFolders: List<String> = emptyList(),
    val mediaViewMode: MediaViewMode = MediaViewMode.FOLDERS,
    val mediaLayoutMode: MediaLayoutMode = MediaLayoutMode.LIST,

    // Network browser
    val networkSortBy: Sort.By = Sort.By.TITLE,
    val networkSortOrder: Sort.Order = Sort.Order.ASCENDING,
    val networkMediaLayoutMode: MediaLayoutMode = MediaLayoutMode.LIST,

    // Fields
    val showDurationField: Boolean = true,
    val showFolderDurationField: Boolean = true,
    val showExtensionField: Boolean = false,
    val showPathField: Boolean = true,
    val showResolutionField: Boolean = false,
    val showSizeField: Boolean = false,
    val showThumbnailField: Boolean = true,
    val showPlayedProgress: Boolean = true,

    val newVideoThresholdDays: Int = DEFAULT_NEW_VIDEO_THRESHOLD_DAYS,

    // Thumbnail generation
    val thumbnailGenerationStrategy: ThumbnailGenerationStrategy =
        ThumbnailGenerationStrategy.FRAME_AT_PERCENTAGE,
    val thumbnailFramePosition: Float = DEFAULT_THUMBNAIL_FRAME_POSITION,
    val typographyStyle: TypographyStyle = TypographyStyle.EXPRESSIVE,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.FLOATING,
    val useBottomBarBlur: Boolean = false,
    val miniPlayerProgressStyle: MiniPlayerProgressStyle = MiniPlayerProgressStyle.DEFAULT,
    val nowPlayingSeekbarStyle: SeekbarStyle = SeekbarStyle.WAVY,
    val videoTitleLineLimit: VideoTitleLineLimit = DEFAULT_VIDEO_TITLE_LINE_LIMIT,
    val videoTitleEllipsis: VideoTitleEllipsis = VideoTitleEllipsis.END,
    val playlistItemSorts: Map<Long, Sort> = emptyMap(),
    val showVideoListItemBackgrounds: Boolean = false,
) {

    companion object {
        const val DEFAULT_NEW_VIDEO_THRESHOLD_DAYS = 7
        val DEFAULT_VIDEO_TITLE_LINE_LIMIT = VideoTitleLineLimit.TWO
        const val DEFAULT_THUMBNAIL_FRAME_POSITION = 0.33f
    }
}
