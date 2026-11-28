package io.github.bahuauddimitri.bercail.data.messages

import android.graphics.Rect
import android.os.Bundle

/**
 * The place on the screen an opening grows out of, read in the options Android was given; nothing when no
 * clip-reveal was asked for. The keys and the type are those of `ActivityOptions`, hidden from apps.
 */
internal fun Bundle?.clipReveal(): Rect? {
    if (this == null || getInt("android:activity.animType") != CLIP_REVEAL) return null
    val left = getInt("android:activity.animStartX")
    val top = getInt("android:activity.animStartY")
    return Rect(left, top, left + getInt("android:activity.animWidth"), top + getInt("android:activity.animHeight"))
}

/** `ActivityOptions.ANIM_CLIP_REVEAL`. */
private const val CLIP_REVEAL = 11
