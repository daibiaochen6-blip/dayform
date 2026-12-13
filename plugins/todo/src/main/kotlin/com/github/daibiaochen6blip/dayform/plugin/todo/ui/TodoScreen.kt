package com.github.daibiaochen6blip.dayform.plugin.todo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.github.daibiaochen6blip.dayform.core.ui.CoreTextField
import com.github.daibiaochen6blip.dayform.core.ui.EmptyState
import com.github.daibiaochen6blip.dayform.core.ui.PrimaryButton
import com.github.daibiaochen6blip.dayform.plugin.todo.data.TodoItem
import com.github.daibiaochen6blip.dayform.plugin.todo.data.TodoRepository
import kotlinx.coroutines.launch

/**
 * 待办页面。只用内核 UI 组件与主题，不自己建导航、不自己建主题。
 */
@Composable
fun TodoScreen(
    repository: TodoRepository,
    onCreate: (TodoItem) -> Unit,
    onComplete: (TodoItem) -> Unit,
) {
    val items by repository.items.collectAsState()
    var input by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { repository.refresh() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(text = "待办", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            CoreTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "添加一条待办",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            PrimaryButton(
                text = "添加",
                onClick = {
                    val text = input.trim()
                    if (text.isNotEmpty()) {
                        scope.launch {
                            val created = repository.add(text)
                            if (created != null) {
                                input = ""
                                onCreate(created)
                            }
                        }
                    }
                },
            )
        }

        Spacer(Modifier.height(16.dp))

        if (items.isEmpty()) {
            EmptyState(
                title = "还没有待办",
                description = "在上方输入框添加第一条",
            )
        } else {
            items.forEach { item ->
                TodoRow(
                    item = item,
                    onToggle = { checked ->
                        scope.launch {
                            val updated = repository.setDone(item.id, checked)
                            if (checked && updated != null) {
                                onComplete(updated)
                            }
                        }
                    },
                    onDelete = { scope.launch { repository.remove(item.id) } },
                )
            }
        }
    }
}

@Composable
private fun TodoRow(
    item: TodoItem,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.done, onCheckedChange = onToggle)
        Text(
            text = item.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            color = if (item.done) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        TextButton(onClick = onDelete) {
            Text(text = "删除")
        }
    }
}
