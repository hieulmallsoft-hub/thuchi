package com.sothuchi.app.ui.screens

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.sothuchi.app.ui.components.appear
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import com.sothuchi.app.ui.components.softCard
import com.sothuchi.app.ui.components.PillToggle
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.ui.components.BackTopBar
import com.sothuchi.app.ui.components.ColorChoices
import com.sothuchi.app.ui.components.IconBubble
import com.sothuchi.app.ui.tr
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(
    data: Snapshot,
    snack: SnackbarHostState,
    initialType: TxnType,
    onSave: (Category) -> Unit,
    onRemove: suspend (Category) -> Boolean,
    onBack: () -> Unit,
) {
    var type by rememberSaveable { mutableStateOf(initialType) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val list = data.categories.filter { it.type == type }
    val msgDeleted = tr("Category deleted", "Đã xóa danh mục")
    val msgArchived = tr("Already used, so it was hidden instead. Past entries keep it.", "Danh mục đã được dùng nên được ẩn đi, các ghi chép cũ vẫn giữ.")

    // Bring a freshly added category into view: it goes to the end of the list, usually off screen.
    val listState = rememberLazyListState()
    var shown by remember(type) { mutableIntStateOf(list.size) }
    LaunchedEffect(list.size) {
        if (list.size > shown) listState.animateScrollToItem(list.size - 1)
        shown = list.size
    }

    Scaffold(
        topBar = { BackTopBar(tr("Categories", "Danh mục"), onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { adding = true }, icon = { Icon(Icons.Default.Add, tr("New category", "Thêm danh mục")) }, text = { Text(tr("New category", "Thêm danh mục")) }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary, shape = androidx.compose.foundation.shape.CircleShape)
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Column(Modifier.padding(pad)) {
            val types = listOf(TxnType.EXPENSE to tr("Spending", "Chi tiêu"), TxnType.INCOME to tr("Income", "Thu nhập"))
            PillToggle(types, type, { type = it }, Modifier.padding(horizontal = 20.dp))
            LazyColumn(state = listState, contentPadding = PaddingValues(20.dp, 14.dp, 20.dp, 110.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(list, key = { _, c -> c.id }) { i, c ->
                    Column(Modifier.appear(i, distance = 18f).animateItem().fillMaxWidth().softCard(MaterialTheme.shapes.medium).clickable { editing = c }) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(c.icon, color = c.color)
                            Spacer(Modifier.width(12.dp))
                            Text(c.name, Modifier.weight(1f), fontWeight = FontWeight.Medium,
                                color = if (c.archived) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified)
                            if (c.archived) Text(tr("Hidden", "Đã ẩn"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        val c = editing
        CategoryDialog(
            initial = c,
            takenNames = list.filter { it.id != c?.id }.map { it.name },
            onDismiss = { adding = false; editing = null },
            onSave = { name, icon, color ->
                onSave(c?.copy(name = name, icon = icon, color = color) ?: Category(name = name, icon = icon, color = color, type = type, sort = list.size))
                adding = false; editing = null
            },
            onRemove = c?.let { { editing = null; scope.launch { snack.showSnackbar(if (onRemove(it)) msgDeleted else msgArchived) } } },
            onRestore = c?.takeIf { it.archived }?.let { { onSave(it.copy(archived = false)); editing = null } },
        )
    }
}

@Composable
fun CategoryDialog(
    initial: Category?,
    takenNames: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit,
    onRemove: (() -> Unit)?,
    onRestore: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "📦") }
    var color by remember { mutableStateOf(initial?.color ?: ColorChoices[3]) }
    var confirmRemove by remember { mutableStateOf(false) }
    val duplicate = takenNames.any { it.equals(name.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("New category", "Thêm danh mục") else tr("Edit category", "Sửa danh mục")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text(tr("Name", "Tên")) }, singleLine = true,
                    isError = duplicate, supportingText = if (duplicate) ({ Text(tr("That name is already used", "Tên này đã có rồi")) }) else null, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                // A picture of your own instead of an emoji: from the gallery or taken now.
                val context = androidx.compose.ui.platform.LocalContext.current
                val photo = com.sothuchi.app.ui.components.rememberPhotoPicker { uri ->
                    com.sothuchi.app.data.PhotoStore.saveIcon(context, uri)?.let { icon = it }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconBubble(icon, 48.dp, color)
                    OutlinedButton(onClick = photo.gallery, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(tr("Pick photo", "Chọn ảnh")) }
                    OutlinedButton(onClick = photo.camera, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(tr("Take photo", "Chụp ảnh")) }
                }
                Spacer(Modifier.height(12.dp))
                IconColorPicker(icon, color, { icon = it }, { color = it })
                if (onRestore != null) TextButton(onClick = onRestore) { Text(tr("Show it again", "Hiện lại")) }
                if (onRemove != null && initial?.archived == false) TextButton(onClick = { confirmRemove = true }) { Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && !duplicate, onClick = { onSave(name.trim(), icon, color) }) { Text(tr("Save", "Lưu")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "Hủy")) } },
    )

    if (confirmRemove && onRemove != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(tr("Delete this category?", "Xóa danh mục này?")) },
            text = {
                Text(tr(
                    "Its budget, if any, is removed too. If it has entries it will be hidden instead, so your history still adds up.",
                    "Ngân sách của danh mục (nếu có) cũng bị bỏ. Nếu danh mục đã có ghi chép, nó sẽ được ẩn đi để lịch sử vẫn đúng.",
                ))
            },
            confirmButton = { TextButton(onClick = { confirmRemove = false; onRemove() }) { Text(tr("Delete", "Xóa"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(tr("Cancel", "Hủy")) } },
        )
    }
}
