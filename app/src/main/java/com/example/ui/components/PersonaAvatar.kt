package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import coil.compose.AsyncImage
import com.example.R
import com.example.model.TherapistActor
import com.example.ui.theme.LocalPersonaColors

@Composable
fun actorAccentColor(actor: TherapistActor) = when (actor) {
    TherapistActor.SOCRATIC_CBT -> MaterialTheme.colorScheme.primary
    TherapistActor.FREUD -> LocalPersonaColors.current.freudAccent
    TherapistActor.ELENA_TCC -> LocalPersonaColors.current.elenaAccent
}

@Composable
fun actorContainerColor(actor: TherapistActor) = when (actor) {
    TherapistActor.SOCRATIC_CBT -> MaterialTheme.colorScheme.primaryContainer
    TherapistActor.FREUD -> LocalPersonaColors.current.freudContainer
    TherapistActor.ELENA_TCC -> LocalPersonaColors.current.elenaContainer
}

@Composable
fun PersonaAvatar(
    actor: TherapistActor,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val drawableRes = when (actor) {
        TherapistActor.SOCRATIC_CBT -> R.drawable.img_socratic_avatar
        TherapistActor.FREUD -> R.drawable.img_freud_avatar
        TherapistActor.ELENA_TCC -> R.drawable.img_elena_avatar
    }
    val contentDesc = when (actor) {
        TherapistActor.SOCRATIC_CBT -> stringResource(R.string.socratic_avatar_cd)
        TherapistActor.FREUD -> stringResource(R.string.freud_avatar_cd)
        TherapistActor.ELENA_TCC -> stringResource(R.string.elena_avatar_cd)
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null

    AsyncImage(
        model = drawableRes,
        contentDescription = contentDesc,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(1.5.dp, actorAccentColor(actor).copy(alpha = 0.25f), CircleShape)
    )
}
