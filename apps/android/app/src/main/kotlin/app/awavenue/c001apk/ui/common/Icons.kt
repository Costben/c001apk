package app.awavenue.c001apk.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Icons the COUI set does not ship. Path data from Material Icons and Material Symbols (Apache-2.0). */
object AppIcons {
    val ThumbUp: ImageVector by lazy {
        icon(
            "ThumbUp",
            "M1,21h4V9H1v12zM23,10c0,-1.1 -0.9,-2 -2,-2h-6.31l0.95,-4.57 0.03,-0.32c0,-0.41 -0.17,-0.79 " +
                "-0.44,-1.06L14.17,1 7.59,7.59C7.22,7.95 7,8.45 7,9v10c0,1.1 0.9,2 2,2h9c0.83,0 1.54,-0.5 " +
                "1.84,-1.22l3.02,-7.05c0.09,-0.23 0.14,-0.47 0.14,-0.73v-2z",
        )
    }

    val ThumbUpOutlined: ImageVector by lazy {
        icon(
            "ThumbUpOutlined",
            "M9,21h9c0.83,0 1.54,-0.5 1.84,-1.22l3.02,-7.05c0.09,-0.23 0.14,-0.47 0.14,-0.73v-2c0,-1.1 " +
                "-0.9,-2 -2,-2h-6.31l0.95,-4.57 0.03,-0.32c0,-0.41 -0.17,-0.79 -0.44,-1.06L14.17,1 7.58,7.59C7.22," +
                "7.95 7,8.45 7,9v10c0,1.1 0.9,2 2,2zM9,9l4.34,-4.34L12,10h9v2l-3,7H9V9zM1,9h4v12H1z",
        )
    }

    val ChatBubbleOutlined: ImageVector by lazy {
        icon(
            "ChatBubbleOutlined",
            "M20,2L4,2c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2L22,4c0,-1.1 -0.9,-2 -2,-2zM20,16L6,16l-2,2L4,4h16v12z",
        )
    }

    val Smartphone: ImageVector by lazy {
        icon(
            "Smartphone",
            "M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z",
        )
    }

    val Keyboard: ImageVector by lazy {
        icon(
            "Keyboard",
            "M20,5L4,5c-1.1,0 -1.99,0.9 -1.99,2L2,17c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2L22,7c0,-1.1 " +
                "-0.9,-2 -2,-2zM11,8h2v2h-2L11,8zM11,11h2v2h-2v-2zM8,8h2v2L8,10L8,8zM8,11h2v2L8,13v-2zM7,13L5," +
                "13v-2h2v2zM7,10L5,10L5,8h2v2zM16,17L8,17v-2h8v2zM16,13h-2v-2h2v2zM16,10h-2L14,8h2v2zM19,13h-2v-2h2v2zM19," +
                "10h-2L17,8h2v2z",
        )
    }

    val EmojiEmotions: ImageVector by lazy {
        icon(
            "EmojiEmotions",
            "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42," +
                "0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM15.5,11c0.83,0 1.5,-0.67 1.5,-1.5S16.33,8 " +
                "15.5,8 14,8.67 14,9.5s0.67,1.5 1.5,1.5zM8.5,11c0.83,0 1.5,-0.67 1.5,-1.5S9.33,8 8.5,8 7,8.67 " +
                "7,9.5 7.67,11 8.5,11zM12,17.5c2.33,0 4.31,-1.46 5.11,-3.5L6.89,14c0.8,2.04 2.78,3.5 5.11,3.5z",
        )
    }

    /** The COUI set has no linear home icon, so the selected/unselected pair comes from Material. */
    val HomeOutlined: ImageVector by lazy {
        symbol(
            "HomeOutlined",
            "M240-200h120v-200q0-17 11.5-28.5T400-440h160q17 0 28.5 11.5T600-400v200h120v-360L480-740 240-560v360Zm-80 " +
                "0v-360q0-19 8.5-36t23.5-28l240-180q21-16 48-16t48 16l240 180q15 11 23.5 28t8.5 36v360q0 33-23.5 " +
                "56.5T720-120H560q-17 0-28.5-11.5T520-160v-200h-80v200q0 17-11.5 28.5T400-120H240q-33 0-56.5-23.5T160-200Zm320-270Z",
        )
    }

    val HomeFilled: ImageVector by lazy {
        symbol(
            "HomeFilled",
            "M160-200v-360q0-19 8.5-36t23.5-28l240-180q21-16 48-16t48 16l240 180q15 11 23.5 28t8.5 36v360q0 " +
                "33-23.5 56.5T720-120H600q-17 0-28.5-11.5T560-160v-200q0-17-11.5-28.5T520-400h-80q-17 0-28.5 " +
                "11.5T400-360v200q0 17-11.5 28.5T360-120H240q-33 0-56.5-23.5T160-200Z",
        )
    }

    /** Same reason as [HomeOutlined]: the COUI person icon has no filled counterpart. */
    val PersonOutlined: ImageVector by lazy {
        symbol(
            "PersonOutlined",
            "M480-480q-66 0-113-47t-47-113q0-66 47-113t113-47q66 0 113 47t47 113q0 66-47 113t-113 47ZM160-240v-32q0-34 " +
                "17.5-62.5T224-378q62-31 126-46.5T480-440q66 0 130 15.5T736-378q29 15 46.5 43.5T800-272v32q0 33-23.5 " +
                "56.5T720-160H240q-33 0-56.5-23.5T160-240Zm80 0h480v-32q0-11-5.5-20T700-306q-54-27-109-40.5T480-360q-56 " +
                "0-111 13.5T260-306q-9 5-14.5 14t-5.5 20v32Zm240-320q33 0 56.5-23.5T560-640q0-33-23.5-56.5T480-720q-33 " +
                "0-56.5 23.5T400-640q0 33 23.5 56.5T480-560Zm0-80Zm0 400Z",
        )
    }

    val PersonFilled: ImageVector by lazy {
        symbol(
            "PersonFilled",
            "M480-480q-66 0-113-47t-47-113q0-66 47-113t113-47q66 0 113 47t47 113q0 66-47 113t-113 47ZM160-240v-32q0-34 " +
                "17.5-62.5T224-378q62-31 126-46.5T480-440q66 0 130 15.5T736-378q29 15 46.5 43.5T800-272v32q0 33-23.5 " +
                "56.5T720-160H240q-33 0-56.5-23.5T160-240Z",
        )
    }

    /** The topic header's rating mark: the COUI set has no star. */
    val StarFilled: ImageVector by lazy {
        icon(
            "StarFilled",
            "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z",
        )
    }

    val Tag: ImageVector by lazy {
        icon(
            "Tag",
            "M20,10V8h-4V4h-2v4h-4V4H8v4H4v2h4v4H4v2h4v4h2v-4h4v4h2v-4h4v-2h-4v-4H20zM14,14h-4v-4h4V14z",
        )
    }

    val AlternateEmail: ImageVector by lazy {
        icon(
            "AlternateEmail",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10h5v-2h-5c-4.34,0 -8,-3.66 -8,-8s3.66,-8 8,-8 " +
                "8,3.66 8,8v1.43c0,0.79 -0.71,1.57 -1.5,1.57s-1.5,-0.78 -1.5,-1.57V12c0,-2.76 -2.24,-5 " +
                "-5,-5s-5,2.24 -5,5 2.24,5 5,5c1.38,0 2.64,-0.56 3.54,-1.47 0.65,0.89 1.77,1.47 2.96,1.47 " +
                "1.97,0 3.5,-1.6 3.5,-3.57V12c0,-5.52 -4.48,-10 -10,-10zM12,15c-1.66,0 -3,-1.34 -3,-3 " +
                "s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3z",
        )
    }

    val OpenInFull: ImageVector by lazy {
        icon(
            "OpenInFull",
            "M21,11V3h-8l3.29,3.29l-10,10L3,13v8h8l-3.29,-3.29l10,-10L21,11z",
        )
    }

    val CloseFullscreen: ImageVector by lazy {
        icon(
            "CloseFullscreen",
            "M22,3.41L17.71,7.71L20,10h-6V4l2.29,2.29L20.59,2L22,3.41z" +
                "M2,20.59L6.29,16.29L4,14h6v6l-2.29,-2.29L3.41,22L2,20.59z",
        )
    }

    /** 实况图声音开启：线性扬声器与双声波（来自 Cobo COUI）。 */
    val VolumeOn: ImageVector by lazy {
        outline("VolumeOn") {
            moveTo(11.0f, 5.5f)
            lineTo(6.8f, 9.0f)
            horizontalLineTo(3.8f)
            verticalLineTo(15.0f)
            horizontalLineTo(6.8f)
            lineTo(11.0f, 18.5f)
            close()
            moveTo(14.8f, 8.8f)
            curveTo(16.2f, 10.2f, 16.2f, 13.8f, 14.8f, 15.2f)
            moveTo(17.6f, 6.2f)
            curveTo(20.1f, 9.1f, 20.1f, 14.9f, 17.6f, 17.8f)
        }
    }

    /** 实况图静音：线性扬声器与叉号（来自 Cobo COUI）。 */
    val VolumeOff: ImageVector by lazy {
        outline("VolumeOff") {
            moveTo(11.0f, 5.5f)
            lineTo(6.8f, 9.0f)
            horizontalLineTo(3.8f)
            verticalLineTo(15.0f)
            horizontalLineTo(6.8f)
            lineTo(11.0f, 18.5f)
            close()
            moveTo(15.2f, 9.6f)
            lineTo(19.8f, 14.4f)
            moveTo(19.8f, 9.6f)
            lineTo(15.2f, 14.4f)
        }
    }

    /** 线性描边下载管理图标，与顶栏 Store / Search 的 1.9dp 线性风格一致。 */
    val DownloadOutlined: ImageVector by lazy {
        outline("DownloadOutlined") {
            moveTo(12.0f, 4.5f)
            verticalLineTo(15.0f)
            moveTo(8.0f, 11.0f)
            lineTo(12.0f, 15.0f)
            lineTo(16.0f, 11.0f)
            moveTo(5.0f, 17.5f)
            verticalLineTo(18.5f)
            curveTo(5.0f, 19.33f, 5.67f, 20.0f, 6.5f, 20.0f)
            horizontalLineTo(17.5f)
            curveTo(18.33f, 20.0f, 19.0f, 19.33f, 19.0f, 18.5f)
            verticalLineTo(17.5f)
        }
    }

    /** 紧凑向下折线箭头，用于分割下载胶囊右侧的源切换按钮。 */
    val ChevronDown: ImageVector by lazy {
        outline("ChevronDown") {
            moveTo(6.5f, 9.5f)
            lineTo(12.0f, 15.0f)
            lineTo(17.5f, 9.5f)
        }
    }

    private fun outline(name: String, shape: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = shape,
            )
        }.build()

    private fun icon(name: String, path: String) = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black)).build()

    /** Material Symbols are drawn on a 960 grid whose y axis runs from -960 to 0. */
    private fun symbol(name: String, path: String) = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        group(translationY = 960f) {
            addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
        }
    }.build()
}
