package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Session
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryKind
import javax.inject.Inject

@HiltViewModel
class CategoriesManagerViewModel @Inject constructor(
    session: Session,
    private val repo: BudgetRepository,
) : ViewModel() {
    val ledger = session.ledger

    fun saveGroup(id: String?, name: String, kind: CategoryKind, icon: String, color: Int, sort: Int) {
        viewModelScope.launch { repo.saveCategoryGroup(id, name, kind, icon, color, sort) }
    }

    fun saveCategory(id: String?, name: String, kind: CategoryKind, groupId: String?, icon: String, color: Int, sort: Int) {
        viewModelScope.launch { repo.saveCategory(id, name, kind, groupId, icon, color, sort) }
    }

    fun archiveGroup(id: String) {
        viewModelScope.launch { repo.archiveCategoryGroup(id, true) }
    }

    fun archiveCategory(id: String) {
        viewModelScope.launch { repo.archiveCategory(id, true) }
    }
}

private sealed class EditTarget {
    data class Grp(val group: CategoryGroup?) : EditTarget()
    data class Cat(val category: Category?, val presetGroupId: String?) : EditTarget()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagerRoute(onBack: () -> Unit) {
    val vm: CategoriesManagerViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val palette = LocalPalette.current
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var editMode by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var sheetGroupId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }

    val groups = ledger.categoryGroups.filter { it.kind == kind && !it.archived }
    val groupIds = groups.map { it.id }.toSet()
    val standalone = ledger.categories.filter {
        it.kind == kind && !it.archived && (it.groupId == null || it.groupId !in groupIds)
    }.sortedBy { it.sort }

    Column(Modifier.fillMaxSize().background(palette.page).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ArrowBack, "Назад", tint = palette.ink, modifier = Modifier.clickable(onClick = onBack).padding(4.dp))
            Text("Статьи", color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 8.dp))
            Icon(
                Icons.Outlined.Edit, "Правка",
                tint = if (editMode) palette.positive else palette.ink,
                modifier = Modifier.clickable { editMode = !editMode }.padding(8.dp),
            )
            Icon(Icons.Outlined.Add, "Добавить", tint = palette.ink, modifier = Modifier.clickable { showAdd = true }.padding(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(CategoryKind.EXPENSE to "Расходы", CategoryKind.INCOME to "Доходы").forEach { (k, label) ->
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if (kind == k) palette.button else palette.card)
                        .clickable { kind = k; sheetGroupId = null }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (kind == k) palette.buttonInk else palette.ink, fontWeight = FontWeight.Bold)
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(groups, key = { "g" + it.id }) { g ->
                Tile(g.name, g.iconKey, g.colorIdx, true, editMode) {
                    if (editMode) editing = EditTarget.Grp(g) else sheetGroupId = g.id
                }
            }
            items(standalone, key = { "c" + it.id }) { c ->
                Tile(c.name, c.iconKey, c.colorIdx, false, editMode) { editing = EditTarget.Cat(c, null) }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Добавить") },
            text = {
                Column {
                    Text("Новая группа", color = palette.ink, modifier = Modifier.fillMaxWidth().clickable {
                        showAdd = false; editing = EditTarget.Grp(null)
                    }.padding(12.dp))
                    Text("Новая статья", color = palette.ink, modifier = Modifier.fillMaxWidth().clickable {
                        showAdd = false; editing = EditTarget.Cat(null, null)
                    }.padding(12.dp))
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Отмена") } },
        )
    }

    val sheetGroup = groups.firstOrNull { it.id == sheetGroupId }
    if (sheetGroup != null) {
        val subs = ledger.categories.filter { it.groupId == sheetGroup.id && !it.archived }.sortedBy { it.sort }
        ModalBottomSheet(onDismissRequest = { sheetGroupId = null }, containerColor = palette.page) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CategoryIconBadge(sheetGroup.iconKey, sheetGroup.colorIdx, isGroup = true, size = 48.dp)
                    Text(sheetGroup.name, color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
                }
                Spacer(Modifier.height(12.dp))
                if (subs.isEmpty()) Text("В группе пока нет статей", color = palette.muted)
                subs.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            Box(Modifier.weight(1f)) {
                                Tile(c.name, c.iconKey, c.colorIdx, false, false) { editing = EditTarget.Cat(c, sheetGroup.id) }
                            }
                        }
                        repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SoftButton("Добавить статью в группу") { editing = EditTarget.Cat(null, sheetGroup.id) }
                Spacer(Modifier.height(8.dp))
                SoftButton("Изменить группу") { editing = EditTarget.Grp(sheetGroup) }
                Spacer(Modifier.height(8.dp))
                SoftButton("Архивировать группу") { vm.archiveGroup(sheetGroup.id); sheetGroupId = null }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    when (val e = editing) {
        is EditTarget.Grp -> EntityEditDialog(
            title = if (e.group == null) "Новая группа" else "Группа",
            initialName = e.group?.name ?: "",
            initialIcon = e.group?.iconKey ?: "folder",
            initialColor = e.group?.colorIdx ?: 0,
            groups = null,
            initialGroupId = null,
            onDismiss = { editing = null },
            onArchive = e.group?.let { g -> { vm.archiveGroup(g.id); editing = null; sheetGroupId = null } },
            onSave = { name, icon, color, _ ->
                vm.saveGroup(e.group?.id, name, kind, icon, color, e.group?.sort ?: groups.size)
                editing = null
            },
        )
        is EditTarget.Cat -> EntityEditDialog(
            title = if (e.category == null) "Новая статья" else "Статья",
            initialName = e.category?.name ?: "",
            initialIcon = e.category?.iconKey ?: "star",
            initialColor = e.category?.colorIdx ?: 0,
            groups = groups,
            initialGroupId = e.category?.groupId ?: e.presetGroupId,
            onDismiss = { editing = null },
            onArchive = e.category?.let { c -> { vm.archiveCategory(c.id); editing = null } },
            onSave = { name, icon, color, gid ->
                vm.saveCategory(
                    e.category?.id, name, kind, gid, icon, color,
                    e.category?.sort ?: (ledger.categories.size + 1),
                )
                editing = null
            },
        )
        null -> {}
    }
}

@Composable
private fun Tile(name: String, iconKey: String, colorIdx: Int, isGroup: Boolean, editMode: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            CategoryIconBadge(iconKey, colorIdx, isGroup = isGroup, size = 48.dp)
            if (editMode) Icon(Icons.Outlined.Edit, null, tint = palette.ink, modifier = Modifier.size(14.dp))
        }
        Text(
            name, color = palette.ink, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun EntityEditDialog(
    title: String,
    initialName: String,
    initialIcon: String,
    initialColor: Int,
    groups: List<CategoryGroup>?,
    initialGroupId: String?,
    onDismiss: () -> Unit,
    onArchive: (() -> Unit)?,
    onSave: (String, String, Int, String?) -> Unit,
) {
    val palette = LocalPalette.current
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    var color by remember { mutableStateOf(initialColor) }
    var groupId by remember { mutableStateOf(initialGroupId) }
    var picker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                Row(
                    Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).clickable { picker = true }.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryIconBadge(icon, color, isGroup = groups == null, size = 48.dp)
                    Text("Иконка и цвет", color = palette.ink, modifier = Modifier.padding(start = 12.dp))
                }
                if (groups != null) {
                    Text("Группа", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf<CategoryGroup?>(null) + groups).forEach { g ->
                            val sel = g?.id == groupId
                            Text(
                                g?.name ?: "Без группы",
                                color = if (sel) palette.buttonInk else palette.ink,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) palette.button else palette.card)
                                    .clickable { groupId = g?.id }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                if (onArchive != null) {
                    Text(
                        "Архивировать", color = palette.negative, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 16.dp).clickable(onClick = onArchive),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onSave(name, icon, color, groupId) }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
    if (picker) {
        IconAndColorPickerDialog(
            initialIconKey = icon,
            initialColorIdx = color,
            onDismiss = { picker = false },
            onConfirm = { i, c -> icon = i; color = c; picker = false },
        )
    }
}
