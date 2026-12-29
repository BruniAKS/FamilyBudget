package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryKind
import javax.inject.Inject
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Pure, testable drag & drop resolution logic
// ---------------------------------------------------------------------------

internal sealed interface DragTarget {
    data class StandaloneCategory(val category: Category) : DragTarget
    data class GroupHeader(val group: CategoryGroup) : DragTarget
    data class GroupedCategory(val category: Category, val group: CategoryGroup) : DragTarget
    data object UngroupZone : DragTarget
}

internal sealed interface DropResolution {
    data class CreateNewGroup(val dragged: Category, val target: Category) : DropResolution
    data class MoveToGroupDirect(val dragged: Category, val targetGroup: CategoryGroup) : DropResolution
    data class ConfirmMoveToGroup(
        val dragged: Category,
        val targetCategory: Category,
        val targetGroup: CategoryGroup,
    ) : DropResolution
    data class RemoveFromGroup(val dragged: Category) : DropResolution
    data object NoOp : DropResolution
}

internal fun resolveDropAction(dragged: Category, target: DragTarget): DropResolution = when (target) {
    is DragTarget.StandaloneCategory ->
        if (target.category.id == dragged.id) DropResolution.NoOp
        else if (dragged.groupId == null) DropResolution.CreateNewGroup(dragged, target.category)
        else DropResolution.NoOp
    is DragTarget.GroupHeader ->
        if (dragged.groupId == target.group.id) DropResolution.NoOp
        else DropResolution.MoveToGroupDirect(dragged, target.group)
    is DragTarget.GroupedCategory ->
        if (target.category.id == dragged.id || dragged.groupId == target.group.id) DropResolution.NoOp
        else DropResolution.ConfirmMoveToGroup(dragged, target.category, target.group)
    DragTarget.UngroupZone ->
        if (dragged.groupId != null) DropResolution.RemoveFromGroup(dragged)
        else DropResolution.NoOp
}

internal fun hitTestBounds(pointer: Offset, boundsMap: Map<String, Rect>): String? =
    boundsMap.entries
        .filter { it.value.size.width > 0f && it.value.size.height > 0f }
        .firstOrNull { it.value.contains(pointer) }?.key

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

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

    fun createGroupWithCategories(name: String, kind: CategoryKind, catIds: List<String>, icon: String, color: Int) {
        viewModelScope.launch {
            repo.mergeArticles(name, kind, catIds, icon, color, ledger.value.categoryGroups.count { it.kind == kind })
        }
    }

    fun moveCategoryToGroup(categoryId: String, groupId: String?) {
        val c = ledger.value.categories.firstOrNull { it.id == categoryId } ?: return
        viewModelScope.launch {
            repo.saveCategory(c.id, c.name, c.kind, groupId, c.iconKey, c.colorIdx, c.sort)
        }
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

// ---------------------------------------------------------------------------
// Route
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagerRoute(initialKind: CategoryKind = CategoryKind.EXPENSE, onBack: () -> Unit) {
    val vm: CategoriesManagerViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    CategoriesManagerBody(
        ledger = ledger,
        initialKind = initialKind,
        onBack = onBack,
        onSaveGroup = { id, name, kind, icon, color, sort -> vm.saveGroup(id, name, kind, icon, color, sort) },
        onSaveCategory = { id, name, kind, gid, icon, color, sort -> vm.saveCategory(id, name, kind, gid, icon, color, sort) },
        onArchiveGroup = { vm.archiveGroup(it) },
        onArchiveCategory = { vm.archiveCategory(it) },
        onCreateGroupWithCategories = { name, kind, ids, icon, color -> vm.createGroupWithCategories(name, kind, ids, icon, color) },
        onMoveCategoryToGroup = { catId, groupId -> vm.moveCategoryToGroup(catId, groupId) },
    )
}

// ---------------------------------------------------------------------------
// Body
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagerBody(
    ledger: Ledger,
    initialKind: CategoryKind = CategoryKind.EXPENSE,
    onBack: () -> Unit,
    onSaveGroup: (String?, String, CategoryKind, String, Int, Int) -> Unit,
    onSaveCategory: (String?, String, CategoryKind, String?, String, Int, Int) -> Unit,
    onArchiveGroup: (String) -> Unit,
    onArchiveCategory: (String) -> Unit,
    onCreateGroupWithCategories: (String, CategoryKind, List<String>, String, Int) -> Unit,
    onMoveCategoryToGroup: (String, String?) -> Unit,
) {
    val palette = LocalPalette.current
    var kind by remember(initialKind) { mutableStateOf(initialKind) }
    var query by androidx.compose.runtime.saveable.rememberSaveable(kind) { mutableStateOf("") }
    var editMode by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }

    // Groups start collapsed
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    // Drag & drop state
    val boundsMap = remember { mutableStateMapOf<String, Rect>() }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var draggedCategory by remember { mutableStateOf<Category?>(null) }
    var dragPointer by remember { mutableStateOf(Offset.Zero) }
    var hoveredTargetKey by remember { mutableStateOf<String?>(null) }
    var pendingMerge by remember { mutableStateOf<Pair<Category, Category>?>(null) }
    var pendingJoin by remember { mutableStateOf<Triple<Category, Category, CategoryGroup>?>(null) }
    var newGroupName by remember { mutableStateOf("") }

    val gridState: LazyGridState = rememberLazyGridState()

    // Keep dynamic data available inside the single, never-restarting pointerInput
    val currentLedger by rememberUpdatedState(ledger)
    val currentKind by rememberUpdatedState(kind)
    val currentOnMoveCategoryToGroup by rememberUpdatedState(onMoveCategoryToGroup)
    val currentBoundsMap by rememberUpdatedState(boundsMap)

    val groups = ledger.categoryGroups.filter { it.kind == kind && !it.archived }
    val groupIds = groups.map { it.id }.toSet()
    val standalone = ledger.categories.filter {
        it.kind == kind && !it.archived && it.name.contains(query.trim(), true) && (it.groupId == null || it.groupId !in groupIds)
    }.sortedBy { it.sort }

    fun categoryById(id: String): Category? = currentLedger.categories.firstOrNull { it.id == id }?.let { c ->
        if (c.groupId != null && currentLedger.categoryGroups.none { it.id == c.groupId && !it.archived }) c.copy(groupId = null) else c
    }
    fun groupById(id: String): CategoryGroup? =
        currentLedger.categoryGroups.firstOrNull { it.id == id && it.kind == currentKind && !it.archived }

    fun targetForKey(key: String?): DragTarget? {
        if (key == null) return null
        return when {
            key == "ungroup_zone" -> DragTarget.UngroupZone
            key.startsWith("group_") -> groupById(key.removePrefix("group_"))?.let { DragTarget.GroupHeader(it) }
            key.startsWith("cat_") -> {
                val c = categoryById(key.removePrefix("cat_")) ?: return null
                if (c.kind != currentKind || c.archived) return null
                val g = c.groupId?.let { groupById(it) }
                if (g != null) DragTarget.GroupedCategory(c, g) else DragTarget.StandaloneCategory(c)
            }
            else -> null
        }
    }

    fun clearDrag() {
        draggedCategory = null
        dragPointer = Offset.Zero
        hoveredTargetKey = null
    }

    fun handleDrop() {
        val d = draggedCategory ?: return clearDrag()
        val target = targetForKey(hoveredTargetKey)
        val resolution = if (target != null) resolveDropAction(d, target) else DropResolution.NoOp
        when (resolution) {
            is DropResolution.CreateNewGroup -> pendingMerge = resolution.dragged to resolution.target
            is DropResolution.MoveToGroupDirect -> currentOnMoveCategoryToGroup(resolution.dragged.id, resolution.targetGroup.id)
            is DropResolution.ConfirmMoveToGroup ->
                pendingJoin = Triple(resolution.dragged, resolution.targetCategory, resolution.targetGroup)
            is DropResolution.RemoveFromGroup -> currentOnMoveCategoryToGroup(resolution.dragged.id, null)
            DropResolution.NoOp -> Unit
        }
        clearDrag()
    }

    Box(Modifier.fillMaxSize().background(palette.page)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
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
                            .clickable { kind = k }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (kind == k) palette.buttonInk else palette.ink, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Box(Modifier.fillMaxWidth()) {
                OutlinedTextField(query, { query = it }, singleLine = true,
                label = { Text("Поиск по статьям и группам") },
                trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Сброс") } },
                modifier = Modifier.fillMaxWidth())
                if (draggedCategory?.groupId != null) {
                    DisposableEffect(Unit) { onDispose { boundsMap.remove("ungroup_zone") } }
                    Box(Modifier.matchParentSize().testTag("ungroup_zone")
                        .background(palette.card)
                        .border(if (hoveredTargetKey == "ungroup_zone") 3.dp else 1.dp, palette.button, RoundedCornerShape(12.dp))
                        .onGloballyPositioned { coords ->
                            containerCoords?.let { boundsMap["ungroup_zone"] = it.localBoundingBoxOf(coords, clipBounds = false) }
                        }, contentAlignment = Alignment.Center) {
                        Text("Сюда, чтобы извлечь из группы", color = palette.ink, fontSize = 14.sp)
                    }
                }
            }
            Text(
                "Перетащите статью на другую или нажмите на неё и выберите группу",
                color = palette.muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp),
            )

            // Grid container Box: single pointerInput for the whole drag & drop
            Box(
                Modifier
                    .fillMaxSize()
                    .testTag("categories_grid")
                    .onGloballyPositioned { containerCoords = it }
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val key = hitTestBounds(offset, currentBoundsMap)
                                if (key != null && key.startsWith("cat_")) {
                                    val c = categoryById(key.removePrefix("cat_"))
                                    if (c != null && !c.archived && c.kind == currentKind) {
                                        draggedCategory = c
                                        dragPointer = offset
                                        hoveredTargetKey = null
                                    }
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                dragPointer = change.position
                                val draggedKey = draggedCategory?.let { "cat_${it.id}" }
                                val candidates = currentBoundsMap.entries
                                    .filter { it.key != draggedKey && (dragPointer.y >= 0f || it.key == "ungroup_zone") }
                                    .associate { it.key to it.value }
                                hoveredTargetKey = hitTestBounds(dragPointer, candidates)
                            },
                            onDragEnd = { handleDrop() },
                            onDragCancel = { clearDrag() },
                        )
                    },
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    userScrollEnabled = draggedCategory == null,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val d = draggedCategory

                    groups.forEach { g ->
                        val gKey = "group_${g.id}"
                        val members = ledger.categories
                            .filter { it.groupId == g.id && !it.archived && it.kind == kind }
                            .sortedBy { it.sort }
                        val matchingGroup = g.name.contains(query.trim(), true)
                        val shown = members.filter { matchingGroup || it.name.contains(query.trim(), true) }
                        if (!matchingGroup && shown.isEmpty()) return@forEach
                        val expanded = query.isNotBlank() || collapsedGroups[g.id] == false
                        item(key = gKey, span = { GridItemSpan(maxLineSpan) }) {
                            DisposableEffect(gKey) { onDispose { boundsMap.remove(gKey) } }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("group_header_${g.id}")
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (hoveredTargetKey == gKey)
                                            Modifier.border(2.dp, palette.button, RoundedCornerShape(12.dp))
                                        else Modifier
                                    )
                                    .background(palette.card)
                                    .clickable { collapsedGroups[g.id] = expanded }
                                    .onGloballyPositioned { coords ->
                                        containerCoords?.let { boundsMap[gKey] = it.localBoundingBoxOf(coords, clipBounds = false) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryIconBadge(g.iconKey, g.colorIdx, isGroup = true, size = 32.dp)
                                Box(Modifier.weight(1f).padding(start = 8.dp)) {
                                    AutoFitText(
                                        text = g.name,
                                        color = palette.ink,
                                        maxLines = 2,
                                        maxFontSize = 12.sp,
                                        minFontSize = 8.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text("${members.size}", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                                Icon(
                                    if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = if (expanded) "Свернуть" else "Развернуть",
                                    tint = palette.muted,
                                    modifier = Modifier.size(20.dp),
                                )
                                IconButton(onClick = { editing = EditTarget.Grp(g) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Outlined.Edit, "Изменить группу", tint = palette.ink, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (expanded) {
                            item(key = "members_" + g.id, span = { GridItemSpan(maxLineSpan) }) {
                                Column(Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(14.dp))
                                    .border(1.dp, palette.line, RoundedCornerShape(14.dp)).padding(6.dp)) {
                                    val cols = if (LocalDensity.current.fontScale > 1.25f) 2 else 4
                                    shown.chunked(cols).forEach { line ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            line.forEach { c ->
                                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    val cKey = "cat_${c.id}"
                                                    DisposableEffect(cKey) { onDispose { boundsMap.remove(cKey) } }
                                                    val isDragged = d?.id == c.id
                                                    Tile(
                                                        name = c.name, iconKey = c.iconKey, colorIdx = c.colorIdx, isGroup = false, editMode = editMode,
                                                        highlighted = hoveredTargetKey == cKey,
                                                        dimmed = isDragged,
                                                        modifier = Modifier
                                                            .testTag("cat_tile_${c.id}")
                                                            .onGloballyPositioned { coords ->
                                                                containerCoords?.let { boundsMap[cKey] = it.localBoundingBoxOf(coords, clipBounds = false) }
                                                            },
                                                    ) {
                                                        editing = EditTarget.Cat(c, g.id)
                                                    }
                                                    TextButton(onClick = { onMoveCategoryToGroup(c.id, null) },
                                                        contentPadding = PaddingValues(0.dp)) {
                                                        Text("Извлечь", fontSize = 12.sp, color = palette.ink)
                                                    }
                                                }
                                            }
                                            repeat(cols - line.size) { Box(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (standalone.isNotEmpty() && groups.isNotEmpty()) {
                        item(key = "standalone", span = { GridItemSpan(maxLineSpan) }) {
                            Text("Отдельные статьи", color = palette.muted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    items(standalone, key = { "cat_${it.id}" }) { c ->
                        val cKey = "cat_${c.id}"
                        DisposableEffect(cKey) { onDispose { boundsMap.remove(cKey) } }
                        val isDragged = d?.id == c.id
                        Tile(
                            name = c.name, iconKey = c.iconKey, colorIdx = c.colorIdx, isGroup = false, editMode = editMode,
                            highlighted = hoveredTargetKey == cKey,
                            dimmed = isDragged,
                            modifier = Modifier
                                .testTag("cat_tile_${c.id}")
                                .onGloballyPositioned { coords ->
                                    containerCoords?.let { boundsMap[cKey] = it.localBoundingBoxOf(coords, clipBounds = false) }
                                },
                        ) {
                            editing = EditTarget.Cat(c, null)
                        }
                    }
                }
                val d = draggedCategory
                // Floating drag preview following dragPointer
                if (d != null) {
                    Box(
                        Modifier
                            .offset { IntOffset(dragPointer.x.roundToInt(), dragPointer.y.roundToInt()) }
                            .graphicsLayer { translationX = -size.width / 2f; translationY = -size.height / 2f }
                            .alpha(0.85f)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CategoryIconBadge(d.iconKey, d.colorIdx, isGroup = false, size = 48.dp)
                            AutoFitText(
                                text = d.name,
                                color = palette.ink,
                                maxLines = 2,
                                maxFontSize = 12.sp,
                                minFontSize = 8.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        // Auto-scroll while dragging near top/bottom edges
        val d = draggedCategory
        val density = LocalDensity.current
        if (d != null) {
            LaunchedEffect(d) {
                val edge = with(density) { 64.dp.toPx() }
                while (isActive) {
                    val coords = containerCoords
                    if (coords != null) {
                        val height = coords.size.height.toFloat()
                        val pos = dragPointer
                        val delta = when {
                            pos.y < 0f -> 0f
                            pos.y < edge -> -((edge - pos.y) * 0.25f).coerceIn(2f, 24f)
                            pos.y > height - edge -> ((pos.y - (height - edge)) * 0.25f).coerceIn(2f, 24f)
                            else -> 0f
                        }
                        if (delta != 0f) gridState.scrollBy(delta)
                    }
                    delay(16L)
                }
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

    // Drag: create new group from two standalone categories
    if (pendingMerge != null) {
        val (a, b) = pendingMerge!!
        LaunchedEffect(pendingMerge) { newGroupName = "" }
        AlertDialog(
            onDismissRequest = { pendingMerge = null },
            title = { Text("Новая группа") },
            text = {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it },
                    label = { Text("Название группы") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newGroupName.isNotBlank()) {
                        onCreateGroupWithCategories(newGroupName.trim(), kind, listOf(a.id, b.id), "folder", 0)
                    }
                    pendingMerge = null
                }) { Text("Создать") }
            },
            dismissButton = { TextButton(onClick = { pendingMerge = null }) { Text("Отмена") } },
        )
    }

    // Drag: drop onto category that already belongs to a group — always confirm
    if (pendingJoin != null) {
        val (dragged, target, grp) = pendingJoin!!
        AlertDialog(
            onDismissRequest = { pendingJoin = null },
            title = { Text("Перенести статью") },
            text = {
                Text("Перенести «${dragged.name}» в группу «${grp.name}»?")
            },
            confirmButton = {
                TextButton(onClick = {
                    onMoveCategoryToGroup(dragged.id, grp.id)
                    pendingJoin = null
                }) { Text("Перенести") }
            },
            dismissButton = { TextButton(onClick = { pendingJoin = null }) { Text("Отмена") } },
        )
    }

    when (val e = editing) {
        is EditTarget.Grp -> EditTargetDialog(
            title = if (e.group == null) "Новая группа" else "Группа",
            initialName = e.group?.name ?: "",
            initialIcon = e.group?.iconKey ?: "folder",
            initialColor = e.group?.colorIdx ?: 0,
            groups = null,
            initialGroupId = null,
            onDismiss = { editing = null },
            onArchive = e.group?.let { g -> { onArchiveGroup(g.id); editing = null } },
            onSave = { name, icon, color, _ ->
                onSaveGroup(e.group?.id, name, kind, icon, color, e.group?.sort ?: groups.size)
                editing = null
            },
        )
        is EditTarget.Cat -> EditTargetDialog(
            title = if (e.category == null) "Новая статья" else "Статья",
            initialName = e.category?.name ?: "",
            initialIcon = e.category?.iconKey ?: "star",
            initialColor = e.category?.colorIdx ?: 0,
            groups = groups,
            initialGroupId = e.category?.groupId?.takeIf { it in groupIds } ?: e.presetGroupId,
            onDismiss = { editing = null },
            onArchive = e.category?.let { c -> { onArchiveCategory(c.id); editing = null } },
            onSave = { name, icon, color, gid ->
                onSaveCategory(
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
fun CategoriesManagerPreview() {
    val ledger = remember { previewLedger() }
    CategoriesManagerBody(
        ledger = ledger,
        initialKind = CategoryKind.EXPENSE,
        onBack = {},
        onSaveGroup = { _, _, _, _, _, _ -> },
        onSaveCategory = { _, _, _, _, _, _, _ -> },
        onArchiveGroup = {},
        onArchiveCategory = {},
        onCreateGroupWithCategories = { _, _, _, _, _ -> },
        onMoveCategoryToGroup = { _, _ -> },
    )
}

// ---------------------------------------------------------------------------
// Tiles & dialogs
// ---------------------------------------------------------------------------

@Composable
private fun Tile(
    name: String,
    iconKey: String,
    colorIdx: Int,
    isGroup: Boolean,
    editMode: Boolean,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (highlighted) Modifier.border(2.dp, palette.button, RoundedCornerShape(12.dp)) else Modifier
            )
            .then(if (dimmed) Modifier.alpha(0.35f) else Modifier)
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            CategoryIconBadge(iconKey, colorIdx, isGroup = isGroup, size = 48.dp)
            if (editMode) Icon(Icons.Outlined.Edit, null, tint = palette.ink, modifier = Modifier.size(14.dp))
        }
        AutoFitText(
            text = name,
            color = palette.ink,
            maxLines = 2,
            maxFontSize = 12.sp,
            minFontSize = 8.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun EditTargetDialog(
    title: String,
    initialName: String,
    initialIcon: String,
    initialColor: Int,
    initialGroupId: String?,
    groups: List<CategoryGroup>?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String?) -> Unit,
    onArchive: (() -> Unit)?,
) {
    val palette = LocalPalette.current
    var name by remember { mutableStateOf(initialName) }
    var icon by remember { mutableStateOf(initialIcon) }
    var color by remember { mutableStateOf(initialColor) }
    var groupId by remember { mutableStateOf(initialGroupId) }
    var picker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    FullScreenEditDialog(
        title = title,
        canSave = name.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = if (onArchive != null) ({ confirmDelete = true }) else null,
        onSave = { if (name.isNotBlank()) onSave(name.trim(), icon, color, groupId) },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Название") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .clickable { picker = true }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconBadge(icon, color, isGroup = groups == null, size = 40.dp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Иконка и цвет", color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Нажмите, чтобы выбрать", color = palette.muted, fontSize = 12.sp)
            }
            Text("›", color = palette.muted, fontSize = 20.sp)
        }
        if (groups != null) {
            Text("Группа", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            var choosing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            EditRow("Категория", groups.find { it.id == groupId }?.name ?: "Без группы") { choosing = true }
            if (choosing) AlertDialog(onDismissRequest = { choosing = false }, title = { Text("Выберите группу") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        (listOf<CategoryGroup?>(null) + groups).forEach { group ->
                            TextButton(onClick = { groupId = group?.id; choosing = false }, modifier = Modifier.fillMaxWidth()) {
                                Text((if (groupId == group?.id) "✓ " else "") + (group?.name ?: "Без группы"))
                            }
                        }
                    }
                }, confirmButton = { TextButton(onClick = { choosing = false }) { Text("Назад") } })
            if (groupId != null) TextButton(onClick = { groupId = null }) { Text("Извлечь из группы") }
        }
    }
    if (picker) {
        IconAndColorPickerDialog(
            initialIconKey = icon,
            initialColorIdx = color,
            onDismiss = { picker = false },
            onConfirm = { i, c -> icon = i; color = c; picker = false },
        )
    }
    if (confirmDelete && onArchive != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить «$name»?") },
            text = {
                Text(
                    if (groups == null) {
                        "Группа будет скрыта в архив, а прежние операции и история сохранятся."
                    } else {
                        "Статья будет скрыта в архив, а прежние операции и история сохранятся."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onArchive()
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            },
        )
    }
}