package com.minimalnotes.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.*

data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val content: String = "",
    val folder: String = "Personal",
    val isPinned: Boolean = false,
    val isBoldDefault: Boolean = false,
    val isItalicDefault: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AppTheme(val label: String) { LIGHT("Light"), DARK("Dark"), OLED("OLED") }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MinimalNotesApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinimalNotesApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("minimal_notes_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    var theme by remember {
        mutableStateOf(
            try { AppTheme.valueOf(prefs.getString("theme", "LIGHT") ?: "LIGHT") }
            catch (_: Exception) { AppTheme.LIGHT }
        )
    }
    var fontSize by remember { mutableFloatStateOf(prefs.getFloat("fontSize", 16f)) }

    var notes by remember {
        val json = prefs.getString("notes", null)
        val loaded: List<Note> = if (json != null) {
            try {
                gson.fromJson(json, object : TypeToken<List<Note>>() {}.type)
            } catch (_: Exception) { emptyList() }
        } else {
            listOf(
                Note(
                    title = "Welcome to Minimal Notes",
                    content = "• Tap the toolbar below to insert checklists, bold headers, or tables.\n• Use Settings to switch between Light, Dark, and OLED themes.\n• Import or export .txt / .md / .json backups anytime.",
                    folder = "Personal",
                    isPinned = true
                )
            )
        }
        mutableStateOf(loaded)
    }

    fun saveNotes(updated: List<Note>) {
        notes = updated
        prefs.edit().putString("notes", gson.toJson(updated)).apply()
    }

    fun saveSettings(newTheme: AppTheme, newFontSize: Float) {
        theme = newTheme
        fontSize = newFontSize
        prefs.edit()
            .putString("theme", newTheme.name)
            .putFloat("fontSize", newFontSize)
            .apply()
    }

    val colorScheme = when (theme) {
        AppTheme.LIGHT -> lightColorScheme(
            primary = Color(0xFFE5A00D),
            background = Color(0xFFF7F7F8),
            surface = Color.White,
            onBackground = Color(0xFF1A1A1A),
            onSurface = Color(0xFF1A1A1A),
            surfaceVariant = Color(0xFFECECEF)
        )
        AppTheme.DARK -> darkColorScheme(
            primary = Color(0xFFF5B82E),
            background = Color(0xFF1C1C1E),
            surface = Color(0xFF2C2C2E),
            onBackground = Color(0xFFF2F2F7),
            onSurface = Color(0xFFF2F2F7),
            surfaceVariant = Color(0xFF3A3A3C)
        )
        AppTheme.OLED -> darkColorScheme(
            primary = Color(0xFFF5B82E),
            background = Color.Black,
            surface = Color(0xFF111111),
            onBackground = Color.White,
            onSurface = Color.White,
            surfaceVariant = Color(0xFF222222)
        )
    }

    var activeNoteId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var showSettings by remember { mutableStateOf(false) }

    val folders = remember(notes) { listOf("All", "Personal", "Work", "Ideas") + notes.map { it.folder }.distinct().filterNot { it in listOf("Personal", "Work", "Ideas") } }

    // Import file launcher
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            try {
                val text = context.contentResolver.openInputStream(it)?.bufferedReader()?.use { r -> r.readText() } ?: ""
                if (text.trimStart().startsWith("[")) {
                    val imported: List<Note> = gson.fromJson(text, object : TypeToken<List<Note>>() {}.type)
                    saveNotes(imported + notes)
                    Toast.makeText(context, "Imported ${imported.size} notes", Toast.LENGTH_SHORT).show()
                } else {
                    val newNote = Note(title = "Imported Note", content = text, folder = "Personal")
                    saveNotes(listOf(newNote) + notes)
                    Toast.makeText(context, "Imported text note", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Import failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Export backup launcher
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.openOutputStream(it)?.use { out ->
                    out.write(gson.toJson(notes).toByteArray())
                }
                Toast.makeText(context, "Backup exported", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    MaterialTheme(colorScheme = colorScheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AnimatedContent(
                targetState = activeNoteId,
                transitionSpec = {
                    if (targetState != null) {
                        slideInHorizontally { it / 3 } + fadeIn() togetherWith fadeOut()
                    } else {
                        fadeIn() togetherWith slideOutHorizontally { it / 3 } + fadeOut()
                    }
                },
                label = "screen"
            ) { noteId ->
                if (noteId == null) {
                    val filteredNotes = notes
                        .filter { selectedFolder == "All" || it.folder == selectedFolder }
                        .filter {
                            searchQuery.isBlank() ||
                                it.title.contains(searchQuery, ignoreCase = true) ||
                                it.content.contains(searchQuery, ignoreCase = true)
                        }
                        .sortedWith(compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAt })

                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("Notes", fontWeight = FontWeight.Bold, fontSize = 28.sp) },
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                                actions = {
                                    IconButton(onClick = { importLauncher.launch(arrayOf("text/*", "application/json")) }) {
                                        Icon(Icons.Default.FileUpload, contentDescription = "Import")
                                    }
                                    IconButton(onClick = { exportLauncher.launch("minimal_notes_backup.json") }) {
                                        Icon(Icons.Default.FileDownload, contentDescription = "Export")
                                    }
                                    IconButton(onClick = { showSettings = true }) {
                                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                                    }
                                }
                            )
                        },
                        floatingActionButton = {
                            FloatingActionButton(
                                onClick = {
                                    val newNote = Note(folder = if (selectedFolder == "All") "Personal" else selectedFolder)
                                    saveNotes(listOf(newNote) + notes)
                                    activeNoteId = newNote.id
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.Black
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "New Note")
                            }
                        }
                    ) { padding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                                .padding(horizontal = 16.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search notes...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = Color.Transparent
                                )
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                items(folders) { folder ->
                                    FilterChip(
                                        selected = selectedFolder == folder,
                                        onClick = { selectedFolder = folder },
                                        label = { Text(folder) }
                                    )
                                }
                            }

                            if (filteredNotes.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No notes yet. Tap + to create one.", color = Color.Gray)
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(top = 6.dp, bottom = 90.dp)
                                ) {
                                    items(filteredNotes, key = { it.id }) { note ->
                                        NoteCard(
                                            note = note,
                                            onClick = { activeNoteId = note.id },
                                            onPinToggle = {
                                                saveNotes(notes.map {
                                                    if (it.id == note.id) it.copy(isPinned = !it.isPinned) else it
                                                })
                                            },
                                            onDelete = {
                                                saveNotes(notes.filterNot { it.id == note.id })
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val currentNote = notes.find { it.id == noteId } ?: run {
                        activeNoteId = null
                        return@AnimatedContent
                    }

                    NoteEditorScreen(
                        note = currentNote,
                        fontSize = fontSize,
                        folders = listOf("Personal", "Work", "Ideas"),
                        onBack = { activeNoteId = null },
                        onUpdate = { updated ->
                            saveNotes(notes.map { if (it.id == updated.id) updated else it })
                        },
                        onDelete = {
                            saveNotes(notes.filterNot { it.id == currentNote.id })
                            activeNoteId = null
                        },
                        onShare = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "${currentNote.title}\n\n${currentNote.content}")
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share note"))
                        }
                    )
                }
            }

            if (showSettings) {
                AlertDialog(
                    onDismissRequest = { showSettings = false },
                    title = { Text("Settings", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Theme", fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppTheme.entries.forEach { t ->
                                    FilterChip(
                                        selected = theme == t,
                                        onClick = { saveSettings(t, fontSize) },
                                        label = { Text(t.label) }
                                    )
                                }
                            }
                            Text("Editor Font Size: ${fontSize.toInt()}sp", fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = fontSize,
                                onValueChange = { saveSettings(theme, it) },
                                valueRange = 13f..24f
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showSettings = false }) {
                            Text("Done")
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    onPinToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = remember(note.updatedAt) {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(note.updatedAt))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title.ifBlank { "Untitled Note" },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onPinToggle, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (note.isPinned) Icons.Default.PushPin else Icons.Default.OutlinedFlag,
                            contentDescription = "Pin",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color.Gray, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = note.content,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 2,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${note.folder} • $dateStr",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                fontSize = 12.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    note: Note,
    fontSize: Float,
    folders: List<String>,
    onBack: () -> Unit,
    onUpdate: (Note) -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    var title by remember(note.id) { mutableStateOf(note.title) }
    var content by remember(note.id) { mutableStateOf(note.content) }
    var folder by remember(note.id) { mutableStateOf(note.folder) }
    var isBold by remember(note.id) { mutableStateOf(note.isBoldDefault) }
    var isItalic by remember(note.id) { mutableStateOf(note.isItalicDefault) }

    fun pushUpdate(
        newTitle: String = title,
        newContent: String = content,
        newFolder: String = folder,
        newBold: Boolean = isBold,
        newItalic: Boolean = isItalic
    ) {
        onUpdate(
            note.copy(
                title = newTitle,
                content = newContent,
                folder = newFolder,
                isBoldDefault = newBold,
                isItalicDefault = newItalic,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(folder, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                },
                actions = {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = isBold,
                        onClick = {
                            isBold = !isBold
                            pushUpdate(newBold = isBold)
                        },
                        label = { Text("B", fontWeight = FontWeight.Bold) }
                    )
                    FilterChip(
                        selected = isItalic,
                        onClick = {
                            isItalic = !isItalic
                            pushUpdate(newItalic = isItalic)
                        },
                        label = { Text("I", fontStyle = FontStyle.Italic) }
                    )
                    AssistChip(
                        onClick = {
                            val next = if (content.isEmpty() || content.endsWith("\n")) "$content☐ " else "$content\n☐ "
                            content = next
                            pushUpdate(newContent = next)
                        },
                        label = { Text("Checklist") },
                        leadingIcon = { Icon(Icons.Default.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    AssistChip(
                        onClick = {
                            val next = if (content.isEmpty() || content.endsWith("\n")) "$content• " else "$content\n• "
                            content = next
                            pushUpdate(newContent = next)
                        },
                        label = { Text("Bullet") }
                    )
                    AssistChip(
                        onClick = {
                            val table = "\n| Col 1 | Col 2 | Col 3 |\n|-------|-------|-------|\n| Item  | Value | Note  |\n"
                            content += table
                            pushUpdate(newContent = content)
                        },
                        label = { Text("Table") },
                        leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    folders.forEach { f ->
                        FilterChip(
                            selected = folder == f,
                            onClick = {
                                folder = f
                                pushUpdate(newFolder = f)
                            },
                            label = { Text(f) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            BasicTextField(
                value = title,
                onValueChange = {
                    title = it
                    pushUpdate(newTitle = it)
                },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (title.isEmpty()) {
                        Text("Title", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    }
                    inner()
                }
            )
            Spacer(modifier = Modifier.height(14.dp))
            BasicTextField(
                value = content,
                onValueChange = {
                    content = it
                    pushUpdate(newContent = it)
                },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = fontSize.sp,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    lineHeight = (fontSize * 1.45f).sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                decorationBox = { inner ->
                    if (content.isEmpty()) {
                        Text("Start typing...", fontSize = fontSize.sp, color = Color.Gray)
                    }
                    inner()
                }
            )
        }
    }
}
