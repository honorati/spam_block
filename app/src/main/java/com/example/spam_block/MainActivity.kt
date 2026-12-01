package com.example.spam_block

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import com.example.spam_block.ui.theme.Spam_blockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Spam_blockTheme {
                SpamBlockScreen()
            }
        }
    }
}

@Composable
private fun SpamBlockScreen() {
    val context = LocalContext.current
    val activity = context as Activity
    val preferences = remember { ScreeningPreferences.preferences(context) }
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    var hasScreeningRole by remember {
        mutableStateOf(roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING))
    }
    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var blockUnknown by remember {
        mutableStateOf(
            preferences.getBoolean(ScreeningPreferences.KEY_BLOCK_UNKNOWN, false) &&
                hasContactsPermission
        )
    }
    var blockedNumbers by remember {
        mutableStateOf(
            preferences.getStringSet(ScreeningPreferences.KEY_BLOCKED_NUMBERS, emptySet())
                .orEmpty().toSortedSet()
        )
    }
    var numberInput by rememberSaveable { mutableStateOf("") }
    var numberError by rememberSaveable { mutableStateOf(false) }
    var hasRequestedContactsPermission by rememberSaveable { mutableStateOf(false) }
    var showContactsRationale by remember { mutableStateOf(false) }
    var showContactsSettings by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasScreeningRole = roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPermission = granted
        if (granted) {
            blockUnknown = true
            preferences.edit().putBoolean(ScreeningPreferences.KEY_BLOCK_UNKNOWN, true).apply()
        } else if (hasRequestedContactsPermission &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)
        ) {
            showContactsSettings = true
        }
    }

    fun requestContactsPermission() {
        hasRequestedContactsPermission = true
        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    fun enableUnknownBlocking() {
        when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED -> {
                hasContactsPermission = true
                blockUnknown = true
                preferences.edit().putBoolean(ScreeningPreferences.KEY_BLOCK_UNKNOWN, true).apply()
            }
            activity.shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) -> {
                showContactsRationale = true
            }
            hasRequestedContactsPermission -> showContactsSettings = true
            else -> requestContactsPermission()
        }
    }

    Scaffold { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Proteção de chamadas", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Bloqueie chamadas indesejadas e escolha quais números podem tocar.",
                style = MaterialTheme.typography.bodyLarge
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ativar filtro", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (hasScreeningRole) "O filtro está autorizado pelo Android."
                        else "Para filtrar chamadas, permita que este app seja o identificador e filtro de chamadas.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!hasScreeningRole) {
                        Button(
                            onClick = {
                                if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                                    roleLauncher.launch(
                                        roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                                    )
                                }
                            },
                            enabled = roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
                        ) {
                            Text("Permitir filtro de chamadas")
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bloquear fora dos contatos", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "A primeira chamada é bloqueada. Se o mesmo número ligar novamente em até 2 minutos, a chamada é permitida.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Switch(
                            checked = blockUnknown && hasContactsPermission,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    enableUnknownBlocking()
                                } else {
                                    blockUnknown = false
                                    preferences.edit()
                                        .putBoolean(ScreeningPreferences.KEY_BLOCK_UNKNOWN, false)
                                        .apply()
                                }
                            }
                        )
                    }
                    if (!hasContactsPermission) {
                        Text(
                            "Acesso aos contatos é necessário para distinguir números desconhecidos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Números bloqueados", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Adicione números que você identificou como spam. Chamadas marcadas como inválidas pela operadora também serão bloqueadas.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = numberInput,
                            onValueChange = {
                                numberInput = it
                                numberError = false
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text("Número de telefone") },
                            singleLine = true,
                            isError = numberError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                        )
                        Button(onClick = {
                            val normalized = PhoneNumberUtils.normalizeNumber(numberInput)
                            if (normalized.isBlank()) {
                                numberError = true
                            } else {
                                val updated = (blockedNumbers + normalized).toSortedSet()
                                blockedNumbers = updated
                                preferences.edit()
                                    .putStringSet(ScreeningPreferences.KEY_BLOCKED_NUMBERS, updated)
                                    .apply()
                                numberInput = ""
                                numberError = false
                            }
                        }) {
                            Text("Adicionar")
                        }
                    }
                    if (numberError) {
                        Text(
                            "Digite um número válido.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (blockedNumbers.isEmpty()) {
                        Text("Nenhum número adicionado.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        blockedNumbers.forEach { number ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(number, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    val updated = (blockedNumbers - number).toSortedSet()
                                    blockedNumbers = updated
                                    preferences.edit()
                                        .putStringSet(ScreeningPreferences.KEY_BLOCKED_NUMBERS, updated)
                                        .apply()
                                }) {
                                    Text("Remover")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "A triagem de chamadas depende do suporte do aparelho e da autorização do Android.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showContactsRationale) {
        AlertDialog(
            onDismissRequest = { showContactsRationale = false },
            title = { Text("Acesso aos contatos") },
            text = { Text("O acesso permite identificar chamadas de pessoas salvas e bloquear apenas números que não estão nos seus contatos.") },
            confirmButton = {
                TextButton(onClick = {
                    showContactsRationale = false
                    requestContactsPermission()
                }) { Text("Continuar") }
            },
            dismissButton = {
                TextButton(onClick = { showContactsRationale = false }) { Text("Agora não") }
            }
        )
    }

    if (showContactsSettings) {
        AlertDialog(
            onDismissRequest = { showContactsSettings = false },
            title = { Text("Permissão necessária") },
            text = { Text("Ative a permissão de contatos nas configurações do app para bloquear números fora da sua agenda.") },
            confirmButton = {
                TextButton(onClick = {
                    showContactsSettings = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    )
                }) { Text("Abrir configurações") }
            },
            dismissButton = {
                TextButton(onClick = { showContactsSettings = false }) { Text("Cancelar") }
            }
        )
    }
}
