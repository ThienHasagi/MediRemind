package com.example.mediremind.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.mediremind.data.ai.ParsedMedicineUiModel
import com.example.mediremind.data.ai.PrescriptionParser
import com.example.mediremind.data.ai.GeminiSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import com.example.mediremind.data.userMessage
import java.io.File
import java.util.concurrent.Executors

@Composable
fun CameraCaptureScreen(
    onBackClick: () -> Unit,
    onParsedMedicines: (List<ParsedMedicineUiModel>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val settings = remember { GeminiSettings(context.applicationContext) }
    val parser = remember { PrescriptionParser(settings::apiKey) }
    var showAiSettings by remember { mutableStateOf(settings.apiKey().isBlank()) }
    var apiKeyInput by remember { mutableStateOf("") }
    var settingsError by remember { mutableStateOf<String?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isParsing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastBitmap by remember { mutableStateOf<Bitmap?>(null) }
    fun scan(bitmap: Bitmap?) {
        if (isParsing) return
        lastBitmap = bitmap
        if (settings.apiKey().isBlank()) {
            showAiSettings = true
            return
        }
        coroutineScope.launch {
            parseBitmap(bitmap, parser, { isParsing = it }, { errorMessage = it }, onParsedMedicines)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            errorMessage = "Ứng dụng cần quyền Camera để chụp đơn thuốc."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                scan(withContext(Dispatchers.IO) { loadBitmapFromUri(context, uri) })
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101820))
    ) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    PreviewView(viewContext).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                },
                update = { previewView ->
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    cameraProviderFuture.addListener(
                        {
                            try {
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().apply {
                                setSurfaceProvider(previewView.surfaceProvider)
                            }
                            cameraProvider.unbindAll()
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageCapture
                            )
                            } catch (failure: Exception) {
                                errorMessage = "Không mở được camera. Thử mở lại hoặc chọn ảnh từ Thư viện."
                            }
                        },
                        ContextCompat.getMainExecutor(context)
                    )
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Quay lại",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = "Chụp rõ toàn bộ đơn thuốc",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = { showAiSettings = true }, enabled = !isParsing) {
                    Text("AI", color = Color.White)
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        color = Color(0xFFFFCDD2),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = Color(0xAA000000),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp)
                    )
                    if (lastBitmap != null) {
                        Button(onClick = { scan(lastBitmap) }, enabled = !isParsing) { Text("Thử quét lại ảnh") }
                    }
                    Button(onClick = onBackClick, enabled = !isParsing) { Text("Quay lại để nhập thuốc thủ công") }
                }
                if (!hasCameraPermission) {
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Cấp quyền Camera") }
                    Button(onClick = {
                        runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}"))) }
                    }) { Text("Mở cài đặt quyền") }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { galleryLauncher.launch("image/*") },
                        enabled = !isParsing,
                        modifier = Modifier.height(58.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF455A64),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null
                        )
                        Text("  Thư viện", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val outputFile = File(
                                context.cacheDir,
                                "prescription_${System.currentTimeMillis()}.jpg"
                            )
                            val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
                            imageCapture.takePicture(
                                outputOptions,
                                cameraExecutor,
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(
                                        outputFileResults: ImageCapture.OutputFileResults
                                    ) {
                                        coroutineScope.launch {
                                            val bitmap = withContext(Dispatchers.IO) {
                                                try { loadBitmapFromUri(context, Uri.fromFile(outputFile)) }
                                                finally { outputFile.delete() }
                                            }
                                            scan(bitmap)
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        coroutineScope.launch { errorMessage = "Không thể chụp ảnh. Hãy thử lại hoặc chọn ảnh từ Thư viện." }
                                    }
                                }
                            )
                        },
                        enabled = hasCameraPermission && !isParsing,
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE53935),
                            contentColor = Color.White
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = "Chụp đơn thuốc",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
            }
        }

        if (isParsing) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = Color.White)
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "AI đang quét đơn thuốc...",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
    if (showAiSettings) {
        AlertDialog(
            onDismissRequest = { showAiSettings = false; apiKeyInput = ""; settingsError = null },
            title = { Text("Kết nối Gemini AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Nhập API key từ Google AI Studio. Ảnh đơn thuốc sẽ được gửi đến Google để đọc tên thuốc và cách dùng. Bạn cần kiểm tra kết quả trước khi lưu.")
                    TextButton(onClick = {
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                            Uri.parse("https://aistudio.google.com/apikey"))) }
                    }) { Text("Lấy API key từ Google AI Studio") }
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it; settingsError = null },
                        label = { Text("Gemini API key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = settingsError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    settingsError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = apiKeyInput.isNotBlank(), onClick = {
                    try {
                        settings.saveApiKey(apiKeyInput)
                        apiKeyInput = ""
                        settingsError = null
                        errorMessage = null
                        showAiSettings = false
                        lastBitmap?.let { scan(it) }
                    } catch (failure: Exception) {
                        settingsError = "Không lưu được API key. Vui lòng thử lại."
                    }
                }) { Text("Lưu và tiếp tục") }
            },
            dismissButton = { TextButton(onClick = { showAiSettings = false; apiKeyInput = ""; settingsError = null }) { Text("Đóng") } }
        )
    }
}

private suspend fun parseBitmap(
    bitmap: Bitmap?,
    parser: PrescriptionParser,
    onLoadingChange: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onParsedMedicines: (List<ParsedMedicineUiModel>) -> Unit
) {
    if (bitmap == null) {
        onError("Không đọc được ảnh đơn thuốc.")
        return
    }

    onLoadingChange(true)
    onError(null)
    try {
    val result = withTimeout(45_000) { withContext(Dispatchers.IO) {
        parser.parsePrescription(bitmap)
    } }

    result.onSuccess { medicines ->
        if (medicines.isEmpty()) {
            onError("AI chưa đọc được thuốc nào từ ảnh. Vui lòng chụp lại rõ hơn hoặc nhập thủ công.")
        } else {
            onParsedMedicines(medicines)
        }
    }.onFailure { error ->
        val detail = error.message.orEmpty().lowercase()
        onError(when {
            detail.contains("chưa cấu hình") -> "Chưa cấu hình dịch vụ AI. Bạn có thể nhập thuốc thủ công."
            detail.contains("429") || detail.contains("quota") -> "Gemini đã hết hạn mức hoặc đang nhận quá nhiều yêu cầu. Chờ một lúc rồi thử lại hoặc nhập thủ công."
            detail.contains("api key") || detail.contains("403") || detail.contains("401") -> "Gemini từ chối truy cập. Cần kiểm tra khóa API; bạn vẫn có thể nhập thuốc thủ công."
            detail.contains("404") || detail.contains("not found") -> "Mô hình Gemini không khả dụng. Cần cập nhật cấu hình AI; bạn vẫn có thể nhập thuốc thủ công."
            detail.contains("không tìm thấy thuốc") -> "AI chưa đọc được thuốc nào từ ảnh. Vui lòng chụp lại đơn rõ hơn."
            error is java.io.IOException -> error.userMessage()
            else -> "Không đọc được đơn thuốc từ Gemini. Kiểm tra mạng, thử ảnh rõ hơn hoặc nhập thủ công."
        })
    }
    } catch (timeout: kotlinx.coroutines.TimeoutCancellationException) {
        onError("Gemini phản hồi quá lâu. Vui lòng thử quét lại ảnh.")
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (failure: Exception) { onError(failure.userMessage()) }
    finally { onLoadingChange(false) }
}

private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 2400) {
                    val ratio = 2400f / maxSide
                    decoder.setTargetSize((info.size.width * ratio).toInt().coerceAtLeast(1),
                        (info.size.height * ratio).toInt().coerceAtLeast(1))
                }
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val options = BitmapFactory.Options().apply {
                while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 2400) inSampleSize *= 2
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null
            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use {
                    android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)
                } ?: 1
            }.getOrDefault(1)
            val matrix = android.graphics.Matrix().apply {
                when (orientation) {
                    2 -> setScale(-1f, 1f)
                    3 -> setRotate(180f)
                    4 -> setScale(1f, -1f)
                    5 -> { setRotate(90f); postScale(-1f, 1f) }
                    6 -> setRotate(90f)
                    7 -> { setRotate(-90f); postScale(-1f, 1f) }
                    8 -> setRotate(-90f)
                }
            }
            if (matrix.isIdentity) bitmap else {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    .also { if (it !== bitmap) bitmap.recycle() }
            }
        }
    }.getOrNull()
}
