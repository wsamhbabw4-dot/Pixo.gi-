package com.pixoapp.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class HelpArticle(
    val category: String,
    val question: String,
    val answer: String,
)

private val HELP_ARTICLES = listOf(
    HelpArticle(
        "العمل دون إنترنت",
        "ما الذي يعمل دون إنترنت؟",
        "تحرير المشاريع والفيديو والرسم المحلي ومعاينة ملفات GLB تعمل على الجهاز. " +
            "توليد النصوص وVeo وMeshy تحتاج اتصالاً وخدماتها المهيأة.",
    ),
    HelpArticle(
        "الذكاء الاصطناعي",
        "كيف أربط Gemini أو OpenAI؟",
        "أدخل مفتاحك في إعدادات المزوّد داخل الاستوديو. يُحفظ المفتاح مشفراً على الجهاز، " +
            "وتُرسل المطالبات إلى المزوّد الذي اخترته عند طلب التوليد فقط.",
    ),
    HelpArticle(
        "الذكاء الاصطناعي",
        "لماذا لا يعمل توليد Veo؟",
        "يحتاج Veo إلى عنوان خادم Pixo آمن وإعداد Firebase App Check في إصدار التطبيق، " +
            "إضافة إلى الاتصال بالإنترنت.",
    ),
    HelpArticle(
        "التصدير",
        "هل يضيف Pixo علامة مائية؟",
        "لا يضيف Pixo علامة مائية إلى ملفات التصدير التي ينشئها. تظل جودة الفيديو مرتبطة " +
            "بالملف الأصلي وبرنامج الترميز الذي يدعمه الجهاز.",
    ),
    HelpArticle(
        "التوافق",
        "هل يعمل على Android 6 وأجهزة Redmi؟",
        "الحد الأدنى Android 6.0 (API 23) مع دعم ARM 32/64 بت. تختلف إمكانات الأجهزة؛ " +
            "معاينة 3D تحتاج OpenGL ES 3.0، وقد تتطلب MIUI السماح بالتشغيل في الخلفية.",
    ),
    HelpArticle(
        "النماذج ثلاثية الأبعاد",
        "هل إنشاء النماذج مجاني؟",
        "استيراد GLB ومعاينته وتصدير دوران النموذج محلياً. التوليد عبر Meshy يحتاج مفتاح " +
            "حسابك وقد يستهلك رصيداً حسب خطة Meshy.",
    ),
    HelpArticle(
        "الصحة",
        "لماذا لا يظهر Health Connect على Android 6؟",
        "تتطلب خدمة Health Connect نظام Android 8 (API 26) أو أحدث، لذلك تبقى مخفية " +
            "على Android 6 و7 بينما تعمل بقية أدوات Pixo.",
    ),
)

@Composable
fun HelpFaqScreen() {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    val categories = HELP_ARTICLES.map(HelpArticle::category).distinct()
    val filteredArticles = HELP_ARTICLES.filter { article ->
        (selectedCategory == null || article.category == selectedCategory) &&
            (query.isBlank() ||
                article.question.contains(query, ignoreCase = true) ||
                article.answer.contains(query, ignoreCase = true))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "المساعدة والأسئلة الشائعة",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("ابحث في الأسئلة") },
            singleLine = true,
        )
        androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                AssistChip(
                    onClick = { selectedCategory = null },
                    label = { Text("الكل") },
                )
            }
            items(categories) { category ->
                AssistChip(
                    onClick = {
                        selectedCategory = if (selectedCategory == category) null else category
                    },
                    label = { Text(category) },
                )
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filteredArticles) { article ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            article.question,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(article.answer, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            article.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
            if (filteredArticles.isEmpty()) {
                item { Text("لا توجد نتيجة مطابقة.") }
            }
        }
    }
}
