package app.awavenue.c001apk.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.line.At
import io.github.suqi8.coui.kmp.icon.line.ChevronDown as LineChevronDown
import io.github.suqi8.coui.kmp.icon.line.CollapseFullscreen
import io.github.suqi8.coui.kmp.icon.line.Comment
import io.github.suqi8.coui.kmp.icon.line.Download as LineDownload
import io.github.suqi8.coui.kmp.icon.line.Emoji
import io.github.suqi8.coui.kmp.icon.line.ExpandFullscreen
import io.github.suqi8.coui.kmp.icon.line.NavHome as LineNavHome
import io.github.suqi8.coui.kmp.icon.line.NavMe as LineNavMe
import io.github.suqi8.coui.kmp.icon.line.PhoneModel
import io.github.suqi8.coui.kmp.icon.line.ThumbUp as LineThumbUp
import io.github.suqi8.coui.kmp.icon.line.Topic
import io.github.suqi8.coui.kmp.icon.line.VolumeOff as LineVolumeOff
import io.github.suqi8.coui.kmp.icon.line.VolumeOn as LineVolumeOn
import io.github.suqi8.coui.kmp.icon.solid.NavHome as SolidNavHome
import io.github.suqi8.coui.kmp.icon.solid.NavMe as SolidNavMe
import io.github.suqi8.coui.kmp.icon.solid.StarFill
import io.github.suqi8.coui.kmp.icon.solid.ThumbUp as SolidThumbUp

/**
 * Semantic aliases onto the unified ColorOS 17 icon set in [COUIIcons], plus CoolApk-specific
 * follow-feed card tab icons.
 */
object AppIcons {
    val ThumbUp: ImageVector get() = COUIIcons.Solid.SolidThumbUp

    val ThumbUpOutlined: ImageVector get() = COUIIcons.Line.LineThumbUp

    val ChatBubbleOutlined: ImageVector get() = COUIIcons.Line.Comment

    val Smartphone: ImageVector get() = COUIIcons.Line.PhoneModel

    val EmojiEmotions: ImageVector get() = COUIIcons.Line.Emoji

    val HomeOutlined: ImageVector get() = COUIIcons.Line.LineNavHome

    val HomeFilled: ImageVector get() = COUIIcons.Solid.SolidNavHome

    /** 酷安底栏「关注」未选态：订阅卡片流（1.8dp 圆角矩形 + 实心头像圆点 + 三条动态线）。 */
    val FollowOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "FollowOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(
                "M8.1,3.5 H15.9 A4.6,4.6 0 0,1 20.5,8.1 V15.9 A4.6,4.6 0 0,1 15.9,20.5 " +
                    "H8.1 A4.6,4.6 0 0,1 3.5,15.9 V8.1 A4.6,4.6 0 0,1 8.1,3.5 Z " +
                    "M11.7,8.4 H16.5 M7.1,12.8 H16.5 M7.1,16.1 H13.4",
            ),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).addPath(
            pathData = addPathNodes(
                "M6.25,8.4 A1.65,1.65 0 1,0 9.55,8.4 A1.65,1.65 0 1,0 6.25,8.4 Z",
            ),
            fill = SolidColor(Color.Black),
        ).build()
    }

    /** 酷安底栏「关注」选中态：同骨架实心订阅卡片流（EvenOdd 镂空圆点与动态短线）。 */
    val FollowFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "FollowFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(
                "M7.9,2.7 H16.1 A5.2,5.2 0 0,1 21.3,7.9 V16.1 A5.2,5.2 0 0,1 16.1,21.3 " +
                    "H7.9 A5.2,5.2 0 0,1 2.7,16.1 V7.9 A5.2,5.2 0 0,1 7.9,2.7 Z " +
                    "M6.05,8.1 A1.75,1.75 0 1,0 9.55,8.1 A1.75,1.75 0 1,0 6.05,8.1 Z " +
                    "M12.1,7.2 H16.1 A0.9,0.9 0 0,1 17.0,8.1 V8.1 A0.9,0.9 0 0,1 16.1,9.0 " +
                    "H12.1 A0.9,0.9 0 0,1 11.2,8.1 V8.1 A0.9,0.9 0 0,1 12.1,7.2 Z " +
                    "M7.425,11.7 H16.075 A0.925,0.925 0 0,1 17.0,12.625 V12.625 A0.925,0.925 0 0,1 16.075,13.55 " +
                    "H7.425 A0.925,0.925 0 0,1 6.5,12.625 V12.625 A0.925,0.925 0 0,1 7.425,11.7 Z " +
                    "M7.425,15.2 H12.775 A0.925,0.925 0 0,1 13.7,16.125 V16.125 A0.925,0.925 0 0,1 12.775,17.05 " +
                    "H7.425 A0.925,0.925 0 0,1 6.5,16.125 V16.125 A0.925,0.925 0 0,1 7.425,15.2 Z",
            ),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        ).build()
    }

    val PersonOutlined: ImageVector get() = COUIIcons.Line.LineNavMe

    val PersonFilled: ImageVector get() = COUIIcons.Solid.SolidNavMe

    val StarFilled: ImageVector get() = COUIIcons.Solid.StarFill

    val Tag: ImageVector get() = COUIIcons.Line.Topic

    val AlternateEmail: ImageVector get() = COUIIcons.Line.At

    val OpenInFull: ImageVector get() = COUIIcons.Line.ExpandFullscreen

    val CloseFullscreen: ImageVector get() = COUIIcons.Line.CollapseFullscreen

    val VolumeOn: ImageVector get() = COUIIcons.Line.LineVolumeOn

    val VolumeOff: ImageVector get() = COUIIcons.Line.LineVolumeOff

    val DownloadOutlined: ImageVector get() = COUIIcons.Line.LineDownload

    val ChevronDown: ImageVector get() = COUIIcons.Line.LineChevronDown

    /** 6-dot vertical reorder handle for draggable list rows. */
    val DragHandle: ImageVector by lazy {
        ImageVector.Builder(
            name = "DragHandle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).addPath(
            pathData = addPathNodes(
                "M9,5.5 A1.35,1.35 0 1,0 9,8.2 A1.35,1.35 0 1,0 9,5.5 Z " +
                    "M15,5.5 A1.35,1.35 0 1,0 15,8.2 A1.35,1.35 0 1,0 15,5.5 Z " +
                    "M9,10.65 A1.35,1.35 0 1,0 9,13.35 A1.35,1.35 0 1,0 9,10.65 Z " +
                    "M15,10.65 A1.35,1.35 0 1,0 15,13.35 A1.35,1.35 0 1,0 15,10.65 Z " +
                    "M9,15.8 A1.35,1.35 0 1,0 9,18.5 A1.35,1.35 0 1,0 9,15.8 Z " +
                    "M15,15.8 A1.35,1.35 0 1,0 15,18.5 A1.35,1.35 0 1,0 15,15.8 Z",
            ),
            fill = SolidColor(Color.Black),
        ).build()
    }
}
