package com.example.chararchive

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
private fun sectionName(section: Section?): String = when {
    section == null -> ""
    else -> section.title
}

@Composable
private fun SearchAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Filled.Search, stringResource(R.string.search), Modifier.size(34.dp), Color.White)
    }
}

@Composable
fun LibraryScreen(vm: AppViewModel) {
    val c = colors
    val sections = remember(vm.version) { vm.repo.sections() }
    val people = remember(vm.version) { vm.repo.characters() }
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var search by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<Section?>(null) }

    BackHandler(enabled = search != null) { search = null }

    val query = search.orEmpty().trim()
    val shown = sections.filter { it.title.contains(query, ignoreCase = true) }
    val found = if (query.isEmpty()) emptyList() else people.filter { it.name.contains(query, ignoreCase = true) }

    Page(
        title = stringResource(R.string.library),
        showBack = false,
        search = search,
        onSearchChange = { search = it },
        actions = {
            SearchAction { search = if (search == null) "" else null }
            IconButton(
                onClick = { vm.open(Screen.Settings) },
                modifier = Modifier.background(c.field, androidx.compose.foundation.shape.CircleShape),
            ) {
                Icon(Icons.Filled.Settings, stringResource(R.string.settings), tint = c.icon)
            }
        },
        buttonText = stringResource(R.string.add_section),
        onButton = { vm.open(Screen.Edit(Field.NEW_SECTION)) },
    ) {
        if (query.isEmpty() && sections.isEmpty()) {
            EmptyMessage(stringResource(R.string.first_section))
            return@Page
        }
        if (query.isNotEmpty() && shown.isEmpty() && found.isEmpty()) {
            EmptyMessage(stringResource(R.string.no_result))
            return@Page
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 22.dp, bottom = 22.dp + LocalBottomSpace.current),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(shown, key = { "s${it.id}" }) { section ->
                SectionCard(
                    vm, section,
                    open = openId == section.id,
                    onToggle = { openId = if (openId == section.id) null else section.id },
                    onDelete = { deleting = section },
                )
            }
            items(found, key = { "c${it.id}" }) { person ->
                Row(
                    Modifier.fillMaxWidth().archiveCard(c.card, c.line)
                        .clickable { vm.open(Screen.Profile(person.id)) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Photo(person.cover, Modifier.size(48.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(person.name, style = heading(19, c.title))
                }
            }
        }
    }

    deleting?.let { section ->
        ConfirmDialog(
            stringResource(R.string.warn_section),
            onYes = {
                vm.repo.deleteSection(section.id)
                vm.refresh()
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun SectionCard(vm: AppViewModel, section: Section, open: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    val c = colors
    Column(Modifier.fillMaxWidth().archiveCard(if (open) c.cardOpen else c.card, c.line)) {
        Row(Modifier.clickable(onClick = onToggle).padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Photo(section.cover, Modifier.size(112.dp, 63.dp)) // 16:9
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(sectionName(section), style = heading(24, c.title), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.character_count, section.count), style = heading(15, c.title))
            }
            Icon(
                if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                null, Modifier.size(36.dp), c.icon,
            )
        }
        if (open) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(c.line))
            Option(stringResource(R.string.view_description), Icons.AutoMirrored.Filled.KeyboardArrowRight) {
                vm.open(Screen.SectionInfo(section.id))
            }
            Option(stringResource(R.string.view_characters), Icons.AutoMirrored.Filled.KeyboardArrowRight) {
                vm.open(Screen.Characters(section.id))
            }
            Option(stringResource(R.string.delete), Icons.Outlined.Delete, onDelete)
        }
    }
}

@Composable
private fun Option(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = heading(17, colors.title), modifier = Modifier.weight(1f))
        Icon(icon, null, tint = colors.icon)
    }
}

@Composable
fun SectionScreen(vm: AppViewModel, sectionId: Long) {
    val section = remember(vm.version) { vm.repo.section(sectionId) } ?: return
    Page(title = sectionName(section), subtitle = stringResource(R.string.description)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PictureBox(vm, "section", sectionId)
            Spacer(Modifier.height(8.dp))
            FieldCard(stringResource(R.string.title), section.title) {
                vm.open(Screen.Edit(Field.SECTION_TITLE, sectionId))
            }
            FieldCard(stringResource(R.string.description), section.description) {
                vm.open(Screen.Edit(Field.SECTION_DESCRIPTION, sectionId))
            }
        }
    }
}

@Composable
fun CharactersScreen(vm: AppViewModel, sectionId: Long) {
    val c = colors
    val section = remember(vm.version) { vm.repo.section(sectionId) }
    val people = remember(vm.version) { vm.repo.characters().filter { it.sectionId == sectionId } }
    var search by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = search != null) { search = null }

    val query = search.orEmpty().trim()
    val shown = people.filter { it.name.contains(query, ignoreCase = true) }

    Page(
        title = sectionName(section),
        subtitle = stringResource(R.string.characters),
        search = search,
        onSearchChange = { search = it },
        actions = { SearchAction { search = if (search == null) "" else null } },
        buttonText = stringResource(R.string.add_character),
        onButton = { vm.open(Screen.Edit(Field.NEW_CHARACTER, sectionId)) },
    ) {
        if (shown.isEmpty()) {
            EmptyMessage(stringResource(if (query.isEmpty()) R.string.first_character else R.string.no_result))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp + LocalBottomSpace.current),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(shown, key = { it.id }) { person ->
                    Column(
                        Modifier.archiveCard(c.card, c.line)
                            .clickable { vm.open(Screen.Profile(person.id)) }.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Photo(person.cover, Modifier.fillMaxWidth().aspectRatio(1f))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            person.name,
                            style = heading(16, c.title),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun ProfileScreen(vm: AppViewModel, characterId: Long) {
    val person = remember(vm.version) { vm.repo.character(characterId) } ?: return
    val section = remember(vm.version) { vm.repo.section(person.sectionId) }
    var deleting by remember { mutableStateOf(false) }

    Page(
        title = sectionName(section),
        subtitle = stringResource(R.string.characters),
        actions = {
            IconButton(onClick = { deleting = true }) {
                Icon(Icons.Outlined.Delete, stringResource(R.string.delete), Modifier.size(30.dp), Color.White)
            }
        },
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(21.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PictureBox(vm, "character", characterId)
            Spacer(Modifier.height(8.dp))
            FieldCard(stringResource(R.string.name), person.name) {
                vm.open(Screen.Edit(Field.CHARACTER_NAME, characterId))
            }
            FieldCard(stringResource(R.string.description), person.description) {
                vm.open(Screen.Edit(Field.CHARACTER_DESCRIPTION, characterId))
            }
        }
    }

    if (deleting) {
        ConfirmDialog(
            stringResource(R.string.warn_character),
            onYes = {
                deleting = false
                vm.back()
                vm.repo.deleteCharacter(characterId)
                vm.refresh()
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
fun EditScreen(vm: AppViewModel, field: Field, id: Long) {
    val c = colors
    val context = LocalContext.current
    val initial = remember {
        when (field) {
            Field.NEW_SECTION, Field.NEW_CHARACTER -> ""
            Field.SECTION_TITLE -> vm.repo.section(id)?.title.orEmpty()
            Field.SECTION_DESCRIPTION -> vm.repo.section(id)?.description.orEmpty()
            Field.CHARACTER_NAME -> vm.repo.character(id)?.name.orEmpty()
            Field.CHARACTER_DESCRIPTION -> vm.repo.character(id)?.description.orEmpty()
        }
    }
    var text by rememberSaveable { mutableStateOf(initial) }
    var discarding by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val nameRequired = stringResource(R.string.name_required)
    val label = stringResource(
        when (field) {
            Field.NEW_SECTION, Field.SECTION_TITLE -> R.string.title
            Field.NEW_CHARACTER, Field.CHARACTER_NAME -> R.string.name
            else -> R.string.description
        },
    )

    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(enabled = text != initial) { discarding = true }

    fun save() {
        val value = text.trim()
        if (field.required && value.isEmpty()) {
            Toast.makeText(context, nameRequired, Toast.LENGTH_SHORT).show()
            return
        }
        when (field) {
            Field.NEW_SECTION -> vm.repo.addSection(value)
            Field.NEW_CHARACTER -> vm.repo.addCharacter(id, value)
            Field.SECTION_TITLE -> vm.repo.update("sections", id, "title", value)
            Field.SECTION_DESCRIPTION -> vm.repo.update("sections", id, "description", value)
            Field.CHARACTER_NAME -> vm.repo.update("characters", id, "name", value)
            Field.CHARACTER_DESCRIPTION -> vm.repo.update("characters", id, "description", value)
        }
        vm.refresh()
        vm.back()
    }

    Page(title = label, buttonText = stringResource(R.string.save), buttonIcon = null, onButton = ::save) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(21.dp)
                .padding(bottom = LocalBottomSpace.current)
                .archiveCard(c.card, c.line).padding(20.dp),
        ) {
            BasicTextField(
                value = text,
                onValueChange = { text = it.take(field.maxLength) },
                singleLine = field.maxLength <= 100,
                minLines = if (field.maxLength > 100) 8 else 1,
                textStyle = body(16, c.title),
                cursorBrush = SolidColor(c.title),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Text(
                "${text.length} / ${field.maxLength}",
                style = body(13, c.faint),
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
            )
        }
    }

    if (discarding) {
        ConfirmDialog(
            stringResource(R.string.discard),
            onYes = { discarding = false; vm.back() },
            onDismiss = { discarding = false },
        )
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }

    fun toggle(key: String) { expanded = if (expanded == key) null else key }

    fun language(code: String) {
        expanded = null
        if (code != vm.lang) {
            vm.saveLang(code)
            (context as Activity).recreate()
        }
    }

    Page(title = stringResource(R.string.settings)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingCard(
                stringResource(R.string.appearance),
                stringResource(if (vm.dark) R.string.dark_mode else R.string.light_mode),
                expanded == "theme",
                { toggle("theme") },
                listOf(
                    stringResource(R.string.light_mode) to { vm.changeDark(false); expanded = null },
                    stringResource(R.string.dark_mode) to { vm.changeDark(true); expanded = null },
                ),
            )
            SettingCard(
                stringResource(R.string.language),
                stringResource(R.string.language_name),
                expanded == "lang",
                { toggle("lang") },
                listOf("English" to { language("en") }, "Indonesia" to { language("id") }),
            )
        }
    }
}

@Composable
private fun SettingCard(
    title: String,
    current: String,
    open: Boolean,
    onToggle: () -> Unit,
    options: List<Pair<String, () -> Unit>>,
) {
    val c = colors
    Column(Modifier.fillMaxWidth().archiveCard(c.card, c.line)) {
        Row(
            Modifier.clickable(onClick = onToggle).padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = heading(25, c.title))
                Text(current, style = heading(16, c.title))
            }
            Icon(
                if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                null, Modifier.size(36.dp), c.icon,
            )
        }
        if (open) {
            options.forEach { (label, onClick) ->
                Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 16.dp)) {
                    Text(label, style = body(15, c.title), modifier = Modifier.weight(1f))
                    if (label == current) Icon(Icons.Filled.Check, null, tint = c.icon)
                }
            }
        }
    }
}
