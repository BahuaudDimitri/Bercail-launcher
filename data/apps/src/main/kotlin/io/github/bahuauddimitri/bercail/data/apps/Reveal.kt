package io.github.bahuauddimitri.bercail.data.apps

import android.app.ActivityOptions
import android.content.Context
import android.graphics.Rect
import android.view.View
import io.github.bahuauddimitri.bercail.core.domain.SourceBounds

/** The bounds as Android writes the place an intent was sent from (`Intent.setSourceBounds`): on the screen. */
fun SourceBounds.asRect(): Rect = Rect(left, top, right, bottom)

/**
 * The opening Android plays for an app touched there: its window grows out of the bounds until it fills the
 * screen (a clip reveal). Android measures the bounds from a view; they are already on the screen, so the view is
 * one that stands in no window, which Android places at the corner of the screen.
 */
fun SourceBounds.reveal(context: Context): ActivityOptions =
    ActivityOptions.makeClipRevealAnimation(View(context), left, top, width, height)
