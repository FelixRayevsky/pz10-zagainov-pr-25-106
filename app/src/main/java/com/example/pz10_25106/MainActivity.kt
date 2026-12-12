
package com.example.pz10_25106

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext



data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                GalleryScreen()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen() {
    var refreshKey by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var cameraUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var cameraIsVideo by remember {
        mutableStateOf(false)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->

        val uri = cameraUri

        if (uri != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }

                context.contentResolver.update(
                    uri,
                    values,
                    null,
                    null
                )

                Toast.makeText(
                    context,
                    "Файл сохранён",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                context.contentResolver.delete(uri, null, null)
            }

            cameraUri = null
            refreshKey++
        }
    }
    var mediaList by remember {
        mutableStateOf<List<MediaEntry>>(emptyList())
    }

    var selectedTab by remember {
        mutableIntStateOf(0)
    }

    var selectedImage by remember {
        mutableStateOf<Uri?>(null)
    }

    var selectedMedia by remember {
        mutableStateOf<MediaEntry?>(null)
    }

    var hasPermission by remember {
        mutableStateOf(false)
    }

    // Разрешения для чтения фотографий и видео
    fun requiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )

            Build.VERSION.SDK_INT >= 33 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            )

            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

    fun checkPermission(): Boolean {
        return requiredPermissions().any { permission ->
            ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    // Запрос разрешений
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            hasPermission = checkPermission()
        }

    // Системное подтверждение удаления
    val deleteLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                refreshKey++
                Toast.makeText(
                    context,
                    "Файл удалён",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    LaunchedEffect(Unit) {
        hasPermission = checkPermission()

        if (!hasPermission) {
            permissionLauncher.launch(requiredPermissions())
        }
    }

    // Обновление галереи при возвращении на экран
    val lifecycleOwner = context as? LifecycleOwner

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshKey++
                hasPermission = checkPermission()
            }
        }

        lifecycleOwner?.lifecycle?.addObserver(observer)

        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
        }
    }

    // Загрузка файлов
    LaunchedEffect(hasPermission, refreshKey) {
        if (hasPermission) {
            mediaList = loadMedia(context)
        }
    }

    // Фильтрация по вкладкам
    val filteredMedia = when (selectedTab) {
        1 -> mediaList.filter { !it.isVideo }
        2 -> mediaList.filter { it.isVideo }
        else -> mediaList
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF171717))
            .padding(12.dp)
    ) {
        Text(
            text = "Моя галерея",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Вкладки
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color(0xFF171717),
            contentColor = Color.White
        ) {
            listOf("Все", "Фото", "Видео")
                .forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                        },
                        text = {
                            Text(title)
                        }
                    )
                }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    cameraIsVideo = false

                    val values = ContentValues().apply {
                        put(
                            MediaStore.MediaColumns.DISPLAY_NAME,
                            "IMG_${System.currentTimeMillis()}.jpg"
                        )
                        put(
                            MediaStore.MediaColumns.MIME_TYPE,
                            "image/jpeg"
                        )
                        put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            "Pictures/Моя галерея"
                        )
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }

                    val uri = context.contentResolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        values
                    )

                    if (uri != null) {
                        cameraUri = uri

                        val intent = Intent(
                            MediaStore.ACTION_IMAGE_CAPTURE
                        ).apply {
                            putExtra(
                                android.provider.MediaStore.EXTRA_OUTPUT,
                                uri
                            )
                            addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                        }

                        cameraLauncher.launch(intent)
                    }
                }
            ) {
                Text("Сделать фото")
            }

            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    cameraIsVideo = true

                    val values = ContentValues().apply {
                        put(
                            MediaStore.MediaColumns.DISPLAY_NAME,
                            "VID_${System.currentTimeMillis()}.mp4"
                        )
                        put(
                            MediaStore.MediaColumns.MIME_TYPE,
                            "video/mp4"
                        )
                        put(
                            MediaStore.MediaColumns.RELATIVE_PATH,
                            "Movies/Моя галерея"
                        )
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }

                    val uri = context.contentResolver.insert(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        values
                    )

                    if (uri != null) {
                        cameraUri = uri

                        val intent = Intent(
                            MediaStore.ACTION_VIDEO_CAPTURE
                        ).apply {
                            putExtra(
                                android.provider.MediaStore.EXTRA_OUTPUT,
                                uri
                            )
                            addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                            )
                        }

                        cameraLauncher.launch(intent)
                    }
                }
            ) {
                Text("Записать видео")
            }
        }
        if (!hasPermission) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Нет доступа к фотографиям и видео",
                    color = Color.White
                )

                Button(
                    onClick = {
                        permissionLauncher.launch(requiredPermissions())
                    }
                ) {
                    Text("Предоставить доступ")
                }
            }
        } else if (filteredMedia.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Медиафайлы не найдены",
                    color = Color.White
                )
            }
        } else {
            // Сетка фотографий и видео
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(
                    items = filteredMedia,
                    key = { it.uri.toString() }
                ) { item ->

                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .combinedClickable(
                                onClick = {
                                    if (item.isVideo) {
                                        try {
                                            val intent = Intent(
                                                Intent.ACTION_VIEW
                                            ).apply {
                                                setDataAndType(
                                                    item.uri,
                                                    "video/*"
                                                )
                                                addFlags(
                                                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                                                )
                                            }

                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "Не удалось открыть видео",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    } else {
                                        selectedImage = item.uri
                                    }
                                },
                                onLongClick = {
                                    selectedMedia = item
                                }
                            )
                    ) {
                        AsyncImage(
                            model = item.uri,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        if (item.isVideo) {
                            Text(
                                text = "▶",
                                fontSize = 28.sp,
                                color = Color.White,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }
        }
    }

    // Увеличенный просмотр фотографии
    selectedImage?.let { uri ->
        AlertDialog(
            onDismissRequest = {
                selectedImage = null
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedImage = null
                    }
                ) {
                    Text("Закрыть")
                }
            },
            text = {
                AsyncImage(
                    model = uri,
                    contentDescription = "Фото",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp),
                    contentScale = ContentScale.Fit
                )
            }
        )
    }

    // Меню действий с выбранным файлом
    selectedMedia?.let { media ->
        AlertDialog(
            onDismissRequest = {
                selectedMedia = null
            },
            title = {
                Text("Действия с файлом")
            },
            text = {
                Text(media.name)
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            selectedMedia = null

                            coroutineScope.launch {
                                val success = copyMedia(context, media)

                                if (success) {
                                    refreshKey++
                                    Toast.makeText(
                                        context,
                                        "Файл скопирован",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Не удалось скопировать файл",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    ) {
                        Text("Копировать")
                    }

                    TextButton(
                        onClick = {
                            try {
                                val request =
                                    MediaStore.createDeleteRequest(
                                        context.contentResolver,
                                        listOf(media.uri)
                                    )

                                deleteLauncher.launch(
                                    IntentSenderRequest.Builder(
                                        request.intentSender
                                    ).build()
                                )
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Не удалось удалить файл",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }

                            selectedMedia = null
                        }
                    ) {
                        Text("Удалить")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        selectedMedia = null
                    }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

// Получение фотографий и видео через MediaStore
suspend fun loadMedia(
    context: android.content.Context
): List<MediaEntry> = withContext(Dispatchers.IO) {

    val resolver = context.contentResolver
    val result = mutableListOf<MediaEntry>()

    val collections = listOf(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true
    )

    collections.forEach { (collection, isVideo) ->

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME
        )

        val sortOrder =
            "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        try {
            resolver.query(
                collection,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->

                val idColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.MediaColumns._ID
                )

                val nameColumn = cursor.getColumnIndexOrThrow(
                    MediaStore.MediaColumns.DISPLAY_NAME
                )

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    val name = cursor.getString(nameColumn)

                    val uri = ContentUris.withAppendedId(
                        collection,
                        id
                    )

                    result.add(
                        MediaEntry(
                            id = id,
                            uri = uri,
                            name = name,
                            isVideo = isVideo
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            // Нет доступа к соответствующей коллекции
        }
    }

    result
}

// Копирование фотографии или видео
suspend fun copyMedia(
    context: android.content.Context,
    media: MediaEntry
): Boolean = withContext(Dispatchers.IO) {

    val resolver = context.contentResolver

    val collection = if (media.isVideo) {
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    } else {
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }

    val dotIndex = media.name.lastIndexOf(".")

    val newName = if (dotIndex > 0) {
        media.name.substring(0, dotIndex) +
                "_копия" +
                media.name.substring(dotIndex)
    } else {
        media.name + "_копия"
    }

    val mimeType = resolver.getType(media.uri)
        ?: if (media.isVideo) "video/mp4" else "image/jpeg"

    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)

        put(
            MediaStore.MediaColumns.RELATIVE_PATH,
            if (media.isVideo) {
                "Movies/Моя галерея"
            } else {
                "Pictures/Моя галерея"
            }
        )

        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }

    val newUri = resolver.insert(collection, values)
        ?: return@withContext false

    try {
        val input = resolver.openInputStream(media.uri)
            ?: throw Exception("Не удалось открыть исходный файл")

        val output = resolver.openOutputStream(newUri)
            ?: throw Exception("Не удалось создать копию")

        input.use { source ->
            output.use { destination ->
                source.copyTo(destination)
            }
        }

        val updateValues = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }

        resolver.update(newUri, updateValues, null, null)

        true
    } catch (e: Exception) {
        resolver.delete(newUri, null, null)
        false
    }
}
