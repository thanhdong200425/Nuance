package com.nuance.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.composables.icons.lucide.R as LucideR

object NuanceIcons {
    @DrawableRes val Search = LucideR.drawable.lucide_ic_search
    @DrawableRes val ReviewCards = LucideR.drawable.lucide_ic_layers_2
    @DrawableRes val VaultBook = LucideR.drawable.lucide_ic_book_open
    @DrawableRes val Settings = LucideR.drawable.lucide_ic_settings
    @DrawableRes val Volume = LucideR.drawable.lucide_ic_volume_2
    @DrawableRes val AudioPlaying = LucideR.drawable.lucide_ic_audio_lines
    @DrawableRes val BookmarkPlus = LucideR.drawable.lucide_ic_bookmark_plus
    @DrawableRes val Check = LucideR.drawable.lucide_ic_check
    @DrawableRes val CheckCircle = LucideR.drawable.lucide_ic_circle_check
    @DrawableRes val Close = LucideR.drawable.lucide_ic_x
    @DrawableRes val ArrowRight = LucideR.drawable.lucide_ic_arrow_right
    @DrawableRes val Sparkles = LucideR.drawable.lucide_ic_sparkles
    @DrawableRes val Eye = LucideR.drawable.lucide_ic_eye
    @DrawableRes val EyeOff = LucideR.drawable.lucide_ic_eye_off
    @DrawableRes val Lock = LucideR.drawable.lucide_ic_lock
    @DrawableRes val Clock = LucideR.drawable.lucide_ic_clock
    @DrawableRes val History = LucideR.drawable.lucide_ic_history
    @DrawableRes val Trash = LucideR.drawable.lucide_ic_trash_2
    @DrawableRes val Sync = LucideR.drawable.lucide_ic_refresh_cw
}

@Composable
fun NuanceIcon(
    @DrawableRes iconRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(id = iconRes),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}
