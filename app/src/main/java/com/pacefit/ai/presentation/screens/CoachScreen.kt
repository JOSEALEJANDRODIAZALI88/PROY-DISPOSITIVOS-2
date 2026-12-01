package com.pacefit.ai.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pacefit.ai.PaceFitApp
import com.pacefit.ai.database.ChatMessageEntity
import com.pacefit.ai.domain.model.AiTask
import com.pacefit.ai.domain.model.ChatMessage
import com.pacefit.ai.domain.model.MessageRole
import com.pacefit.ai.presentation.theme.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun CoachScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as PaceFitApp
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        app.database.chatDao().observeAll().collectLatest { entities ->
            messages = entities.map {
                ChatMessage(
                    id = it.id,
                    role = MessageRole.valueOf(it.role),
                    content = it.content,
                    timestampMs = it.timestampMs,
                    isLocalDemo = it.isLocalDemo,
                    error = it.error
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PaceBg)
            .padding(12.dp)
    ) {
        Text("Asesor IA", style = MaterialTheme.typography.headlineMedium, color = PaceOnBg)
        Text(
            if (app.gatewayConfig.useDemoMode) "Modo DEMO local · sin llamadas reales"
            else "Modo real · gateway Supabase",
            color = PaceMuted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(8.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == MessageRole.USER
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUser) PaceSurface2 else PaceSurface
                    ),
                    shape = RoundedCornerShape(
                        topStart = 16.dp, topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp
                    ),
                    modifier = Modifier.fillMaxWidth(0.92f)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(msg.content, color = PaceOnBg, fontSize = 13.sp)
                        if (msg.isLocalDemo) {
                            Text("Respuesta de demostración", color = PaceWarning, fontSize = 10.sp)
                        }
                        msg.error?.let {
                            Text(it, color = PacePrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (loading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = PacePrimary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Escribe tu pregunta") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PacePrimary,
                    unfocusedBorderColor = PaceOutline
                )
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val text = input.trim()
                    if (text.isEmpty() || loading) return@IconButton
                    input = ""
                    loading = true
                    scope.launch {
                        app.database.chatDao().insert(
                            ChatMessageEntity(
                                role = MessageRole.USER.name,
                                content = text,
                                timestampMs = System.currentTimeMillis(),
                                isLocalDemo = false,
                                error = null
                            )
                        )
                        val response = app.aiGateway.invoke(
                            AiTask.ADVISOR,
                            mapOf(
                                "message" to text,
                                // No se envían nombre, correo ni GPS exacto
                                "context_days" to 7
                            )
                        )
                        val reply = if (response.ok) {
                            response.data?.get("reply")?.toString()
                                ?: response.data?.toString()
                                ?: "Respuesta vacía"
                        } else {
                            "No disponible: ${response.error}. Puedes seguir usando esfuerzo y nutrición localmente."
                        }
                        val isDemo = response.data?.get("demo") == true || app.gatewayConfig.useDemoMode
                        app.database.chatDao().insert(
                            ChatMessageEntity(
                                role = MessageRole.ASSISTANT.name,
                                content = reply,
                                timestampMs = System.currentTimeMillis(),
                                isLocalDemo = isDemo,
                                error = if (!response.ok) response.error else null
                            )
                        )
                        loading = false
                        listState.animateScrollToItem(messages.size)
                    }
                },
                enabled = !loading
            ) {
                Icon(Icons.Default.Send, "Enviar", tint = PacePrimary)
            }
        }
    }
}
