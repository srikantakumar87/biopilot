package io.github.srikantakumar87.biopilot.feature.camera.respiratory

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun FaceOverlay(

    modifier: Modifier =
        Modifier,

    faceBounds: Rect?,

    imageWidth: Int,

    imageHeight: Int

) {

    if (
        faceBounds == null ||
        imageWidth <= 0 ||
        imageHeight <= 0
    ) {
        return
    }

    Canvas(
        modifier = modifier
    ) {

        val scaleX =
            size.width /
                    imageWidth.toFloat()

        val scaleY =
            size.height /
                    imageHeight.toFloat()

        val left =
            faceBounds.left *
                    scaleX

        val top =
            faceBounds.top *
                    scaleY

        val width =
            faceBounds.width() *
                    scaleX

        val height =
            faceBounds.height() *
                    scaleY

        drawRect(

            color =
                Color.Green,

            topLeft =
                Offset(
                    left,
                    top
                ),

            size =
                Size(
                    width,
                    height
                ),

            style =
                Stroke(
                    width =
                        4.dp.toPx()
                )
        )
    }
}