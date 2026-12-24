package app.safetykeyboard.ui.art

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.safetykeyboard.R
import app.safetykeyboard.ui.theme.SafetyColor
import app.safetykeyboard.ui.theme.rememberEntrance

/** Small, flat illustrations for the leading edge of a row. The neighbouring words carry the meaning. */
enum class Spot(@get:DrawableRes val image: Int) {
    Mail(R.drawable.spot_mail),
    Bell(R.drawable.spot_bell),
    Keyboard(R.drawable.spot_keyboard),
    Saved(R.drawable.spot_saved),
    Words(R.drawable.spot_words),
    People(R.drawable.spot_people),
    Counts(R.drawable.spot_counts),
    Offline(R.drawable.spot_offline),
    Lock(R.drawable.spot_lock),
    Download(R.drawable.spot_download),
    Call(R.drawable.spot_call),
    Chats(R.drawable.spot_chats),
    Support(R.drawable.spot_support),
    Device(R.drawable.spot_device),
    Clock(R.drawable.spot_clock),
    Key(R.drawable.spot_key),
    Parcel(R.drawable.spot_parcel),
    Shield(R.drawable.art_guardian_body),
    Move(R.drawable.spot_move),
    Delete(R.drawable.spot_delete),
    Pause(R.drawable.spot_pause),
    Bank(R.drawable.spot_bank),
}

/** Use the artwork edge to edge when moving the individual pieces in a scene. */
@Composable
fun SpotImage(spot: Spot, modifier: Modifier = Modifier) {
    if (spot == Spot.Shield) Box(modifier, Alignment.Center) { Mascot(alive = false, whole = false) }
    else Image(painterResource(spot.image), null, modifier)
}

@Composable
fun SpotIcon(spot: Spot, modifier: Modifier = Modifier, size: Dp = 48.dp, delayMs: Int? = null) {
    val enter = delayMs?.let { rememberEntrance(it) }
    val motion = if (enter == null) Modifier else Modifier.graphicsLayer {
        val distance = 1f - enter.value
        transformOrigin = TransformOrigin(.5f, if (spot == Spot.Bell) .1f else .8f)
        rotationZ = (if (spot == Spot.Bell) -34f else 14f) * distance
        translationY = this.size.height * .32f * distance
        scaleX = 1f - .38f * distance
        scaleY = scaleX
        alpha = (enter.value * 2f).coerceIn(0f, 1f)
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        SpotImage(spot, motion.size(size * .81f))
    }
}

/** Alerts also appear in compact chips and on the keyboard. Keep their original symbols there. */
@Composable
internal fun AdviceIcon(symbol: ImageVector, size: Dp = 44.dp) {
    val spot = when (symbol) {
        SafetyIcons.Bell -> Spot.Bell
        SafetyIcons.Keyboard -> Spot.Keyboard
        SafetyIcons.Bookmark -> Spot.Saved
        SafetyIcons.Check -> Spot.Counts
        SafetyIcons.CloudOff -> Spot.Offline
        SafetyIcons.DeviceCheck -> Spot.Device
        SafetyIcons.Download -> Spot.Download
        SafetyIcons.Phone -> Spot.Call
        SafetyIcons.Chat -> Spot.Chats
        SafetyIcons.Key -> Spot.Key
        SafetyIcons.Clock -> Spot.Clock
        SafetyIcons.Parcel -> Spot.Parcel
        SafetyIcons.People -> Spot.People
        SafetyIcons.Lock -> Spot.Lock
        SafetyIcons.Heart -> Spot.Support
        SafetyIcons.ChatMinus -> Spot.Pause
        SafetyIcons.ShieldCheck -> Spot.Shield
        SafetyIcons.Swap -> Spot.Move
        SafetyIcons.Trash -> Spot.Delete
        else -> null
    }
    if (spot != null) SpotIcon(spot, size = size)
    else Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(symbol, null, Modifier.size(24.dp), SafetyColor.Title)
    }
}
