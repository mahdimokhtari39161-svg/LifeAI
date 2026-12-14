package com.mahdimokhtari.wowai

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

private val Ink = Color(0xFF100D24)
private val Panel = Color(0xFF211B3A)
private val Violet = Color(0xFF9878FF)
private val Cyan = Color(0xFF65E4F2)
private val Muted = Color(0xFFB9B2D0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WowApp() }
    }
}

private data class Feature(val icon: androidx.compose.ui.graphics.vector.ImageVector, val fa: String, val en: String, val mode: String, val color: Color)

@Composable
fun WowApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("wow_ai", Context.MODE_PRIVATE) }
    var english by remember { mutableStateOf(prefs.getBoolean("english", false)) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", null)?.takeIf { it.isNotBlank() } ?: "https://wow-ai-api.onrender.com") }
    var selected by remember { mutableStateOf<Feature?>(null) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var answer by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        photo = uri
        answer = ""
    }
    val features = listOf(
        Feature(Icons.Default.Face, "حدس سن ظاهری", "Apparent age", "age", Color(0xFF9C7BFF)),
        Feature(Icons.Default.AutoAwesome, "کپشن خلاقانه", "Funny caption", "caption", Color(0xFFFF9C75)),
        Feature(Icons.Default.Search, "داخل عکس چیه؟", "What's in this photo?", "objects", Color(0xFF5BD9D0)),
        Feature(Icons.Default.Style, "تحلیل استایل", "Style feedback", "style", Color(0xFFFFD36E))
    )

    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, background = Ink, surface = Panel)) {
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (english) androidx.compose.ui.unit.LayoutDirection.Ltr else androidx.compose.ui.unit.LayoutDirection.Rtl) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17102F), Ink, Color(0xFF0B2230))))) {
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Violet, Cyan))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(27.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("WOW AI", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 1.5.sp)
                            Text(if (english) "Your pocket fun lab" else "آزمایشگاه سرگرمی تو", color = Muted, fontSize = 12.sp)
                        }
                        TextButton(onClick = {
                            english = !english
                            prefs.edit().putBoolean("english", english).apply()
                        }) { Text(if (english) "فا" else "EN", color = Cyan, fontWeight = FontWeight.Bold) }
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, null, tint = Muted) }
                    }

                    if (selected == null) {
                        Text(if (english) "Make every photo a WOW moment ✨" else "هر عکس، یک ماجرای تازه! ✨", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text(if (english) "Pick a tool and let the fun begin." else "یک ابزار انتخاب کن و بزن بریم.", color = Muted, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF4E35A7), Color(0xFF126D83)))).clickable { picker.launch("image/*") }.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (english) "AI PHOTO LAB" else "آزمایشگاه عکس هوشمند", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text(if (english) "Upload a photo to explore" else "عکس انتخاب کن و قابلیت‌ها را امتحان کن", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                            }
                            Icon(Icons.Default.AddPhotoAlternate, null, tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        Text(if (english) "EXPLORE TOOLS" else "ابزارهای جذاب", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
                        LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                            items(features) { feature ->
                                FeatureCard(feature, english) { selected = feature; answer = "" }
                            }
                            item { FunCard(english) }
                            item { QuizCard(english) }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selected = null; answer = "" }) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
                            Text(if (english) selected!!.en else selected!!.fa, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(if (english) "Choose a photo and let WOW AI take a look." else "یک عکس انتخاب کن تا WOW AI بررسی‌اش کند.", color = Muted, modifier = Modifier.padding(bottom = 14.dp))
                        Box(Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(24.dp)).background(Panel).clickable { picker.launch("image/*") }, contentAlignment = Alignment.Center) {
                            if (photo != null) AsyncImage(model = photo, contentDescription = "Selected photo", modifier = Modifier.fillMaxSize())
                            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.AddPhotoAlternate, null, tint = Violet, modifier = Modifier.size(48.dp))
                                Text(if (english) "Tap to choose a photo" else "برای انتخاب عکس لمس کن", color = Muted)
                            }
                        }
                        Button(onClick = {
                            if (photo == null || endpoint.isBlank()) {
                                answer = if (photo == null) (if (english) "Choose a photo first." else "اول یک عکس انتخاب کن.") else (if (english) "Set your AI server URL in Settings first." else "ابتدا نشانی سرور هوش مصنوعی را در تنظیمات وارد کن.")
                            } else {
                                busy = true
                                answer = ""
                                scope.launch {
                                    answer = analyzePhoto(context, endpoint, photo!!, selected!!.mode, english)
                                    busy = false
                                }
                            }
                        }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            else Icon(Icons.Default.AutoAwesome, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (english) "Analyze with AI" else "تحلیل با هوش مصنوعی")
                        }
                        Text(
                            if (english) "Privacy note: when you tap Analyze, this photo is sent to the server URL you configured for AI processing."
                            else "نکته حریم خصوصی: با زدن دکمه تحلیل، عکس برای پردازش هوش مصنوعی به سروری که تنظیم کرده‌ای ارسال می‌شود.",
                            color = Muted, fontSize = 11.sp, lineHeight = 16.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 10.dp, end = 4.dp)
                        )
                        if (answer.isNotBlank()) Card(Modifier.fillMaxWidth().padding(top = 14.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Text(answer, color = Color.White, modifier = Modifier.padding(18.dp), lineHeight = 25.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(if (english) "Entertainment only. Results can be wrong; apparent age is not a verified age." else "صرفاً برای سرگرمی است؛ نتایج ممکن است اشتباه باشند و سن ظاهری، سن واقعی را مشخص نمی‌کند.", color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
                    }
                }

                if (showSettings) {
                    AlertDialog(
                        onDismissRequest = { showSettings = false },
                        title = { Text(if (english) "AI server settings" else "تنظیمات سرور هوش مصنوعی", color = Color.White) },
                        text = {
                            Column {
                                Text(if (english) "Backend base URL (without /api/analyze)" else "آدرس پایه سرور (بدون /api/analyze)", color = Muted, fontSize = 12.sp)
                                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, placeholder = { Text("https://your-server.example") }, singleLine = true)
                                Text(if (english) "Your API key must stay on the server, never in this app." else "کلید API باید فقط روی سرور بماند، نه داخل اپ.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { prefs.edit().putString("endpoint", endpoint.trim().trimEnd('/')).apply(); showSettings = false }) {
                                Text(if (english) "Save" else "ذخیره")
                            }
                        },
                        dismissButton = { TextButton(onClick = { showSettings = false }) { Text(if (english) "Cancel" else "انصراف") } },
                        containerColor = Panel
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(feature: Feature, english: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().height(132.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(feature.color.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                Icon(feature.icon, null, tint = feature.color)
            }
            Text(if (english) feature.en else feature.fa, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun FunCard(english: Boolean) {
    var surpriseIndex by remember { mutableIntStateOf(0) }
    val surprisesFa = listOf("امروز یک عکس از چیزی بگیر که قبلاً به آن توجه نکرده‌ای.", "یک پیام مهربانانه برای یک دوست بفرست.", "۵ دقیقه به یک آهنگ تازه گوش بده.", "یک ایده عجیب برای اختراع بعدی‌ات بنویس.")
    val surprisesEn = listOf("Photograph something you usually overlook.", "Send a kind message to a friend.", "Listen to a new song for five minutes.", "Write down a wild idea for your next invention.")
    Card(Modifier.fillMaxWidth().height(132.dp).clickable { surpriseIndex = (surpriseIndex + 1) % surprisesFa.size }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2143))) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(Icons.Default.Casino, null, tint = Color(0xFFFFC66D), modifier = Modifier.size(30.dp))
            Column {
                Text(if (english) "Daily surprise" else "غافلگیری روزانه", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(if (english) surprisesEn[surpriseIndex] else surprisesFa[surpriseIndex], color = Muted, fontSize = 11.sp, maxLines = 2)
                Text(if (english) "Tap for another idea ↻" else "برای ایده بعدی لمس کن ↻", color = Cyan, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun QuizCard(english: Boolean) {
    var revealed by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().height(132.dp).clickable { revealed = !revealed }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF183B48))) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(Icons.Default.Psychology, null, tint = Cyan, modifier = Modifier.size(30.dp))
            Column {
                Text(if (english) "Quick quiz" else "چیستان سریع", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(if (revealed) (if (english) "An echo!" else "پاسخ: پژواک!") else (if (english) "What answers without speaking? Tap!" else "چه چیزی جواب می‌دهد ولی حرف نمی‌زند؟ لمس کن!"), color = Muted, fontSize = 11.sp)
            }
        }
    }
}

private suspend fun analyzePhoto(context: Context, baseUrl: String, uri: Uri, mode: String, english: Boolean): String = withContext(Dispatchers.IO) {
    try {
        val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
        if (mimeType !in listOf("image/jpeg", "image/png", "image/webp")) {
            return@withContext if (english) "Please choose a JPG, PNG or WEBP image." else "لطفاً عکس با فرمت JPG، PNG یا WEBP انتخاب کن."
        }
        val maxBytes = 8 * 1024 * 1024
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) {
                    return@withContext if (english) "This photo is larger than 8 MB. Choose a smaller image." else "حجم عکس بیشتر از ۸ مگابایت است؛ لطفاً عکس کوچک‌تری انتخاب کن."
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: return@withContext if (english) "Could not read this photo." else "خواندن عکس ممکن نشد."
        val extension = when (mimeType) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("mode", mode)
            .addFormDataPart("language", if (english) "en" else "fa")
            .addFormDataPart("image", "photo.$extension", bytes.toRequestBody(mimeType.toMediaType()))
            .build()
        val request = Request.Builder().url(baseUrl.trimEnd('/') + "/api/analyze").post(body).build()
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (!response.isSuccessful) {
                val detail = json?.optString("error")?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                return@withContext if (english) "Server: $detail" else "خطای سرور: $detail"
            }
            json?.optString("answer")?.takeIf { it.isNotBlank() }
                ?: if (english) "No result returned." else "پاسخی دریافت نشد."
        }
    } catch (e: Exception) {
        if (english) "Connection failed: ${e.message ?: "unknown error"}" else "ارتباط برقرار نشد: ${e.message ?: "خطای نامشخص"}"
    }
}
