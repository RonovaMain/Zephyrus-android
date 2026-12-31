/*
 * Copyright (c) 2026 Ronova
 * DonateDialog.kt is part of Zephyrus.
 *
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dev.ronova.zephyrus.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.ronova.zephyrus.R

private const val USDT_TRC20 = "TXGfjW6bZvr1nv4j9Fsz6e6zCyTujV9Ggk"
private const val BITCOIN = "bc1qhyw7psz68hs0w0p87lz46cy7hnr83ww2nlcvp8"

@Composable
fun DonateDialog(onBoosty: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copied = stringResource(R.string.address_copied)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.support_project)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.donate_note))
                Button(onClick = onBoosty, modifier = Modifier.fillMaxWidth()) { Text("Boosty") }
                listOf("USDT (TRC-20)" to USDT_TRC20, "Bitcoin" to BITCOIN).filter { it.second.isNotEmpty() }.forEach { (name, address) ->
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(address))
                            Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.small,
                    ) { Text("$name\n$address") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.donate_close)) } },
    )
}
