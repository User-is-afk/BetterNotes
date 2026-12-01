package me.myraclez.betternotes.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A short yes/no question. The confirm button is red when `danger` (permanent actions). */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = true,
) {
    val c = Bn.colors
    BnDialog(onDismiss = onDismiss, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(0.92f)) {
        Column(Modifier.padding(24.dp)) {
            Text(title, style = BnType.groupTitle.copy(fontWeight = FontWeight.SemiBold), color = c.text)
            Spacer(Modifier.height(8.dp))
            Text(message, style = BnType.body, color = c.textMuted)
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PillButton("Cancel", onDismiss)
                if (danger) {
                    DangerPillButton(confirm, onConfirm)
                } else {
                    PillButton(confirm, onConfirm, filled = true)
                }
            }
        }
    }
}

@Composable
private fun DangerPillButton(text: String, onClick: () -> Unit) {
    val c = Bn.colors
    Box(
        Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(c.danger)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = BnType.button, color = c.white)
    }
}

/** Asks for a new name; Enter or the button saves. */
@Composable
fun RenameDialog(
    current: String,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Rename notebook",
    confirm: String = "Rename",
) {
    val c = Bn.colors
    var text by remember { mutableStateOf(current) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BnDialog(onDismiss = onDismiss, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(0.92f)) {
        Column(Modifier.padding(24.dp)) {
            Text(title, style = BnType.groupTitle, color = c.text)
            Spacer(Modifier.height(14.dp))
            BnTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                onDone = { if (text.isNotBlank()) onRename(text) },
            )
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PillButton("Cancel", onDismiss)
                PillButton(confirm, { onRename(text) }, filled = true, enabled = text.isNotBlank())
            }
        }
    }
}

/** A short notice with one button, for things that went wrong and need no decision. */
@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit, button: String = "OK") {
    val c = Bn.colors
    BnDialog(onDismiss = onDismiss, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(0.92f)) {
        Column(Modifier.padding(24.dp)) {
            Text(title, style = BnType.groupTitle.copy(fontWeight = FontWeight.SemiBold), color = c.text)
            Spacer(Modifier.height(8.dp))
            Text(message, style = BnType.body, color = c.textMuted)
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                PillButton(button, onDismiss, filled = true)
            }
        }
    }
}

/**
 * Asks for the password of a protected file. `wrongPassword` shows that the last try failed; the field starts
 * empty each time. The password is handed to `onUnlock` and kept nowhere here.
 */
@Composable
fun PasswordDialog(
    title: String,
    message: String,
    wrongPassword: Boolean,
    onUnlock: (String) -> Unit,
    onDismiss: () -> Unit,
    confirm: String = "Open",
) {
    val c = Bn.colors
    var text by remember(wrongPassword) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BnDialog(onDismiss = onDismiss, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(0.92f)) {
        Column(Modifier.padding(24.dp)) {
            Text(title, style = BnType.groupTitle.copy(fontWeight = FontWeight.SemiBold), color = c.text)
            Spacer(Modifier.height(8.dp))
            Text(message, style = BnType.body, color = c.textMuted)
            Spacer(Modifier.height(14.dp))
            BnTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = "Password",
                onDone = { if (text.isNotEmpty()) onUnlock(text) },
                password = true,
            )
            if (wrongPassword) {
                Spacer(Modifier.height(8.dp))
                Text("Wrong password. Try again.", style = BnType.small, color = c.danger)
            }
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                PillButton("Cancel", onDismiss)
                PillButton(confirm, { onUnlock(text) }, filled = true, enabled = text.isNotEmpty())
            }
        }
    }
}
