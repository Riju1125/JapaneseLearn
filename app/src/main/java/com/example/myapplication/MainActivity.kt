package com.example.myapplication

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import org.json.JSONArray
import org.json.JSONObject


val PrimaryPink = Color(0xFFFF85A1)
val DeepOrange = Color(0xFFF57C00)
val SoftBg = Color(0xFFF8F9FB)
val TextDeep = Color(0xFF1A1A1A)
val CardWhite = Color.White
val MaskGrey = Color(0xFFEEEEEE)
val GrammarBlue = Color(0xFF4A90E2)
val NotePurple = Color(0xFF9C27B0)
val ContextGreen = Color(0xFF4CAF50)


data class Vocab(
    val id: Int,
    val kanji: String,
    val kana: String,
    val mean: String,
    val pinyin: String,
    val context: String = ""
)
data class KanaInfo(val char: String, val pinyin: String, val hanzi: String)
data class Grammar(val title: String, val formula: String, val meaning: String, val exampleJp: String, val exampleCn: String)


object NoteManager {
    fun saveNote(context: Context, kanji: String, kana: String, mean: String, usage: String, id: Int? = null) {
        val currentNotes = getNotes(context).toMutableList()
        if (id == null) {
            currentNotes.add(Vocab(System.currentTimeMillis().toInt(), kanji, kana, mean, "", usage))
        } else {
            val index = currentNotes.indexOfFirst { it.id == id }
            if (index != -1) currentNotes[index] = Vocab(id, kanji, kana, mean, "", usage)
        }
        saveToSp(context, currentNotes)
    }
    fun deleteNote(context: Context, id: Int) {
        val currentNotes = getNotes(context).toMutableList()
        currentNotes.removeAll { it.id == id }
        saveToSp(context, currentNotes)
    }
    private fun saveToSp(context: Context, list: List<Vocab>) {
        val sp = context.getSharedPreferences("user_notes_db", Context.MODE_PRIVATE)
        val array = JSONArray()
        list.forEach {
            val obj = JSONObject()
            obj.put("id", it.id); obj.put("kanji", it.kanji); obj.put("kana", it.kana)
            obj.put("mean", it.mean); obj.put("context", it.context)
            array.put(obj)
        }
        sp.edit().putString("notes_json", array.toString()).apply()
    }
    fun getNotes(context: Context): List<Vocab> {
        val sp = context.getSharedPreferences("user_notes_db", Context.MODE_PRIVATE)
        val jsonStr = sp.getString("notes_json", "[]") ?: "[]"
        val array = try { JSONArray(jsonStr) } catch(e: Exception) { JSONArray() }
        val list = mutableListOf<Vocab>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(Vocab(
                obj.optInt("id", i),
                obj.getString("kanji"),
                obj.getString("kana"),
                obj.getString("mean"),
                "",
                obj.optString("context", "")
            ))
        }
        return list
    }
}

// --- 收藏管理 ---
object FavoriteManager {
    fun toggle(context: Context, id: Int) {
        val sp = context.getSharedPreferences("nihongo_fav", Context.MODE_PRIVATE)
        val set = sp.getStringSet("ids", emptySet())?.toMutableSet() ?: mutableSetOf()
        val sid = id.toString()
        if (set.contains(sid)) set.remove(sid) else set.add(sid)
        sp.edit().putStringSet("ids", set).apply()
    }
    fun isFav(context: Context, id: Int): Boolean {
        val sp = context.getSharedPreferences("nihongo_fav", Context.MODE_PRIVATE)
        return sp.getStringSet("ids", emptySet())?.contains(id.toString()) == true
    }
    fun getFavList(context: Context): List<Vocab> {
        val sp = context.getSharedPreferences("nihongo_fav", Context.MODE_PRIVATE)
        val ids = sp.getStringSet("ids", emptySet()) ?: emptySet()
        return NihongoData.wordList.filter { ids.contains(it.id.toString()) }
    }
}

object NihongoData {
    val wordList = mutableStateListOf<Vocab>()
    val grammarList = mutableStateListOf<Grammar>()
    val seionList = mutableStateListOf<KanaInfo>()
    val katakanaList = mutableStateListOf<KanaInfo>()
    val dakuonList = mutableStateListOf<KanaInfo>()
    val youonList = mutableStateListOf<KanaInfo>()

    fun init(context: Context) {
        if (wordList.isNotEmpty()) return
        try {
            val vStr = context.assets.open("vocab.json").bufferedReader().use { it.readText() }
            val vArr = JSONArray(vStr)
            for (i in 0 until vArr.length()) {
                val o = vArr.getJSONObject(i)
                wordList.add(Vocab(o.getInt("id"), o.getString("kanji"), o.getString("kana"), o.getString("mean"), o.optString("pinyin",""), o.optString("context","")))
            }
            val gStr = context.assets.open("grammar.json").bufferedReader().use { it.readText() }
            val gArr = JSONArray(gStr)
            for (i in 0 until gArr.length()) {
                val o = gArr.getJSONObject(i)
                grammarList.add(Grammar(o.getString("title"), o.getString("formula"), o.getString("meaning"), o.getString("exampleJp"), o.getString("exampleCn")))
            }
            val kStr = context.assets.open("kana.json").bufferedReader().use { it.readText() }
            val kRoot = JSONObject(kStr)
            fun parseKana(key: String, target: MutableList<KanaInfo>) {
                val arr = kRoot.getJSONArray(key)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    target.add(KanaInfo(o.getString("char"), o.getString("pinyin"), o.getString("hanzi")))
                }
            }
            parseKana("seion", seionList); parseKana("katakana", katakanaList); parseKana("dakuon", dakuonList); parseKana("youon", youonList)
        } catch (e: Exception) { e.printStackTrace() }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NihongoData.init(this)
        setContent { MaterialTheme { MainAppHost() } }
    }
}

@Composable
fun MainAppHost() {
    var screen by remember { mutableStateOf("main") }
    var currentTab by remember { mutableStateOf("study") }
    var selectedWordIdx by remember { mutableIntStateOf(-1) }
    var deepLearnFrom by remember { mutableStateOf("word") }

    val wordListState = rememberLazyListState()
    val noteListState = rememberLazyListState()
    val favListState = rememberLazyListState()
    val grammarListState = rememberLazyListState()

    BackHandler(enabled = screen != "main") {
        screen = if (screen == "deep") deepLearnFrom else "main"
    }

    Scaffold(
        bottomBar = {
            if (screen == "main") {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selected = currentTab == "study", onClick = { currentTab = "study" }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("学习") })
                    NavigationBarItem(selected = currentTab == "fav", onClick = { currentTab = "fav" }, icon = { Icon(Icons.Default.Favorite, null) }, label = { Text("收藏") })
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding).background(SoftBg)) {
            AnimatedContent(targetState = screen, label = "") { target ->
                when (target) {
                    "main" -> {
                        if (currentTab == "study") HomeView { screen = it }
                        else MyFavoriteView(favListState) { id -> selectedWordIdx = id; deepLearnFrom = "main"; screen = "deep" }
                    }
                    "word" -> WordListView(wordListState, selectedWordIdx, false, { selectedWordIdx = it }, { deepLearnFrom = "word"; screen = "deep" }, { screen = "main" })
                    "note" -> WordListView(noteListState, selectedWordIdx, true, { selectedWordIdx = it }, { deepLearnFrom = "note"; screen = "deep" }, { screen = "main" })
                    "deep" -> DeepLearnView(selectedWordIdx, deepLearnFrom, { selectedWordIdx = it }, { screen = deepLearnFrom })
                    "kana" -> HandwritingView { screen = "main" }
                    "grammar" -> GrammarListView(grammarListState) { screen = "main" }
                }
            }
        }
    }
}

@Composable
fun HomeView(onNav: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState())) {
        Text("こんにちは", fontSize = 16.sp, color = PrimaryPink, fontWeight = FontWeight.Bold)
        Text("JP Learn", fontSize = 34.sp, fontWeight = FontWeight.Black, color = TextDeep)
        Spacer(modifier = Modifier.height(30.dp))
        ModernCard("核心词库", "${NihongoData.wordList.size} N5高频词", Icons.Default.List, PrimaryPink) { onNav("word") }
        Spacer(modifier = Modifier.height(16.dp))
        ModernCard("五十音练字帖", "全音系掌握", Icons.Default.Edit, DeepOrange) { onNav("kana") }
        Spacer(modifier = Modifier.height(16.dp))
        ModernCard("基础语法", "核心N5句型", Icons.Default.Menu, GrammarBlue) { onNav("grammar") }
        Spacer(modifier = Modifier.height(16.dp))
        ModernCard("记词本", "添加私人词库", Icons.Default.Create, NotePurple) { onNav("note") }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WordListView(listState: LazyListState, selectedIndex: Int, isNoteMode: Boolean, onSelect: (Int) -> Unit, onDeep: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    var maskMode by remember { mutableStateOf("none") }
    // 【修复】切换遮罩模式时，自动清空已点开的状态
    val unmaskedItems = remember(maskMode) { mutableStateMapOf<Int, Boolean>() }

    var showEditDialog by remember { mutableStateOf(false) }
    var editingWord by remember { mutableStateOf<Vocab?>(null) }
    var refreshTrigger by remember { mutableStateOf(0) }

    val displayList = remember(refreshTrigger, isNoteMode) {
        if (isNoteMode) NoteManager.getNotes(context) else NihongoData.wordList
    }

    // 新建/编辑对话框
    if (showEditDialog) {
        var kanji by remember { mutableStateOf(editingWord?.kanji ?: "") }
        var kana by remember { mutableStateOf(editingWord?.kana ?: "") }
        var mean by remember { mutableStateOf(editingWord?.mean ?: "") }
        var usage by remember { mutableStateOf(editingWord?.context ?: "") } // 语境输入

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (editingWord == null) "添加新词" else "编辑词条") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = kanji, onValueChange = { kanji = it }, label = { Text("汉字 (可不填)") })
                    OutlinedTextField(value = kana, onValueChange = { kana = it }, label = { Text("假名") })
                    OutlinedTextField(value = mean, onValueChange = { mean = it }, label = { Text("中文意思") })
                    OutlinedTextField(
                        value = usage,
                        onValueChange = { usage = it },
                        label = { Text("使用语境 (何时使用)") },
                        placeholder = { Text("例如：正式场合、对长辈用...") }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (kana.isNotBlank() && mean.isNotBlank()) {
                        NoteManager.saveNote(context, kanji, kana, mean, usage, editingWord?.id)
                        refreshTrigger++
                        showEditDialog = false
                    }
                }) { Text("保存") }
            },
            dismissButton = {
                if (editingWord != null) {
                    TextButton(onClick = {
                        NoteManager.deleteNote(context, editingWord!!.id)
                        refreshTrigger++
                        showEditDialog = false
                    }) { Text("删除", color = Color.Red) }
                } else {
                    TextButton(onClick = { showEditDialog = false }) { Text("取消") }
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
            Text(if(isNoteMode) "我的记词本" else "核心词库", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            if(isNoteMode) IconButton(onClick = { editingWord = null; showEditDialog = true }) { Icon(Icons.Default.Add, null, tint = NotePurple) }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            val modes = listOf("none" to "全显", "kanji" to "遮汉", "kana" to "遮假", "cn" to "遮中")
            modes.forEachIndexed { i, (m, label) ->
                SegmentedButton(selected = maskMode == m, onClick = { maskMode = m }, shape = SegmentedButtonDefaults.itemShape(i, modes.size)) { Text(label, fontSize = 12.sp) }
            }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).padding(16.dp)) {
            itemsIndexed(displayList) { index, item ->
                val isSelected = selectedIndex == index
                val isUnlocked = unmaskedItems[index] ?: false
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        .border(2.dp, if(isSelected) DeepOrange else Color.Transparent, RoundedCornerShape(16.dp))
                        .combinedClickable(
                            onClick = { onSelect(index) },
                            onLongClick = { if(isNoteMode) { editingWord = item; showEditDialog = true } }
                        ),
                    colors = CardDefaults.cardColors(containerColor = CardWhite)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        WordMaskField("汉字", item.kanji, "", maskMode == "kanji" && !isUnlocked) { unmaskedItems[index] = true }
                        Spacer(Modifier.height(8.dp))
                        WordMaskField("假名", item.kana, if(item.pinyin.isNotEmpty()) "[${item.pinyin}]" else "", maskMode == "kana" && !isUnlocked) { unmaskedItems[index] = true }

                        // 【新功能】语境展示区
                        if (item.context.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = ContextGreen.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, null, tint = ContextGreen, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("语境：${item.context}", fontSize = 12.sp, color = ContextGreen, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp, color = Color.LightGray)
                        WordMaskField("中文", item.mean, "", maskMode == "cn" && !isUnlocked, true) { unmaskedItems[index] = true }
                    }
                }
            }
        }
        if (selectedIndex != -1) {
            Button(onClick = onDeep, modifier = Modifier.fillMaxWidth().padding(20.dp).height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = DeepOrange)) { Text("深度学习 / 默写挑战") }
        }
    }
}

@Composable
fun WordMaskField(label: String, text: String, subText: String, isMasked: Boolean, isSmall: Boolean = false, onUnlock: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().clickable { if(isMasked) onUnlock() }) {
        Column {
            Text(label, fontSize = 10.sp, color = Color.Gray)
            Text(text.ifEmpty { "---" }, fontSize = if(isSmall) 18.sp else 24.sp, fontWeight = FontWeight.Bold, color = TextDeep)
            if(subText.isNotEmpty()) Text(subText, fontSize = 14.sp, color = PrimaryPink)
        }
        if (isMasked) {
            Surface(modifier = Modifier.matchParentSize().clip(RoundedCornerShape(8.dp)), color = MaskGrey) {
                Box(contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, null, modifier = Modifier.size(14.dp), tint = Color.Gray)
                        Text(" 点击揭晓", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KanaQuizKeyboard(item: Vocab) {
    var input by remember { mutableStateOf("") }
    var resultStatus by remember { mutableIntStateOf(0) }
    var keyboardType by remember { mutableStateOf("seion") }

    val currentKeys = when(keyboardType) {
        "dakuon" -> listOf(
            "が","ぎ","ぐ","げ","ご", "ざ","じ","ず","ぜ","ぞ",
            "だ","ぢ","づ","で","ど", "ば","び","ぶ","べ","ぼ", "ぱ","ぴ","ぷ","ぺ","ぽ"
        )
        "youon" -> listOf(
            "きゃ","きゅ","きょ","しゃ","しゅ","しょ","ちゃ","ちゅ","ちょ",
            "にゃ","にゅ","にょ","ひゃ","ひゅ","ひょ","みゃ","みゅ","みょ","りゃ","りゅ","りょ",
            "ぎゃ","ぎゅ","ぎょ","じゃ","じゅ","じょ","びゃ","びゅ","びょ","ぴゃ","ぴゅ","ぴょ"
        )
        "katakana" -> listOf(
            "ア","イ","ウ","エ","オ", "カ","キ","ク","ケ","コ", "サ","シ","ス","セ","ソ",
            "タ","チ","ツ","テ","ト", "ナ","ニ","ヌ","ネ","ノ", "ハ","ヒ","フ","ヘ","ホ",
            "マ","ミ","ム","メ","モ", "ヤ","ユ","ヨ", "ラ","リ","ル","レ","ロ", "ワ","ヲ","ン",
            "ァ","ィ","ゥ","ェ","ォ","ッ","ャ","ュ","ョ"
        )
        else -> listOf(
            "あ","い","う","え","お", "か","き","く","け","考", "さ","し","す","せ","そ",
            "た","ち","つ","て","と", "な","に","ぬ","ね","の", "下","ひ","ふ","へ","ほ",
            "ま","み","む","め","も", "や","ゆ","よ", "ら","り","る","れ","ろ", "わ","を","ん",
            "ぁ","ぃ","ぅ","ぇ","ぉ","っ","ゃ","ゅ","ょ"
        ).map {
            // 再次暴力检查防止个别字符偏差
            it.replace("考","こ").replace("下","は")
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        Text("默写单词：${item.mean}", color = Color.Gray)
        if(item.context.isNotEmpty()) {
            Text("提示：${item.context}", fontSize = 12.sp, color = ContextGreen)
        }
        Spacer(Modifier.height(10.dp))

        Box(Modifier.fillMaxWidth().height(50.dp).border(2.dp, if(resultStatus == 1) Color.Green else if(resultStatus == 2) Color.Red else DeepOrange, RoundedCornerShape(12.dp)).background(Color.White, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Text(input, fontSize = 28.sp, color = if(resultStatus == 1) Color.Green else if(resultStatus == 2) Color.Red else DeepOrange)
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("seion" to "清音", "dakuon" to "浊音", "youon" to "拗音", "katakana" to "片假").forEach { (type, label) ->
                FilterChip(selected = keyboardType == type, onClick = { keyboardType = type }, label = { Text(label, fontSize = 11.sp) })
            }
        }

        FlowRow(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Center) {
            currentKeys.forEach { k ->
                Surface(modifier = Modifier.padding(2.dp).size(42.dp).clickable {
                    if(resultStatus != 0) { input = ""; resultStatus = 0 }
                    input += k
                }, shape = RoundedCornerShape(8.dp), color = Color.White, shadowElevation = 1.dp) {
                    Box(contentAlignment = Alignment.Center) { Text(k, fontSize = 16.sp, color = TextDeep) }
                }
            }
        }

        Row(Modifier.padding(vertical = 10.dp)) {
            Button(onClick = { if(input.isNotEmpty()) input = input.dropLast(1); resultStatus = 0 }, colors = ButtonDefaults.buttonColors(containerColor = TextDeep)) { Text("删除") }
            Spacer(Modifier.width(12.dp))
            Button(onClick = { resultStatus = if(input == item.kana) 1 else 2 }, colors = ButtonDefaults.buttonColors(containerColor = DeepOrange)) { Text("提交判断") }
        }
    }
}


@Composable
fun DeepLearnView(idx: Int, fromScreen: String, onIdxChange: (Int) -> Unit, onBack: () -> Unit) {
    var isQuiz by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val dataList = when(fromScreen) {
        "note" -> NoteManager.getNotes(context)
        "main" -> FavoriteManager.getFavList(context)
        else -> NihongoData.wordList
    }
    val safeIdx = idx.coerceIn(0, dataList.size.coerceAtLeast(1) - 1)
    if (dataList.isEmpty()) { onBack(); return }
    val item = dataList[safeIdx]
    var isFav by remember(safeIdx, fromScreen) { mutableStateOf(FavoriteManager.isFav(context, item.id)) }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { if(isQuiz) isQuiz = false else onBack() }) { Icon(if(isQuiz) Icons.Default.ArrowBack else Icons.Default.Close, null) }
            IconButton(onClick = { FavoriteManager.toggle(context, item.id); isFav = !isFav }) {
                Icon(if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if(isFav) Color.Red else Color.Gray)
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!isQuiz) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.align(Alignment.Center)) {
                    Text(item.kanji.ifEmpty { "---" }, fontSize = 60.sp, fontWeight = FontWeight.Black)
                    Text(item.kana, fontSize = 34.sp, color = PrimaryPink)
                    if(item.context.isNotEmpty()) Text("语境：${item.context}", fontSize = 18.sp, color = ContextGreen)
                    Spacer(modifier = Modifier.height(20.dp))
                    Text("中文：${item.mean}", fontSize = 24.sp, color = Color.Gray, textAlign = TextAlign.Center)
                }
            } else { key(safeIdx) { KanaQuizKeyboard(item) } }
        }
        Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                FilledTonalButton(onClick = { if(safeIdx > 0) onIdxChange(safeIdx - 1) }, enabled = safeIdx > 0) { Text("上一词") }
                FilledTonalButton(onClick = { if(safeIdx < dataList.size - 1) onIdxChange(safeIdx + 1) }, enabled = safeIdx < dataList.size - 1) { Text("下一词") }
            }
            Button(onClick = { isQuiz = !isQuiz }, modifier = Modifier.fillMaxWidth().height(60.dp), colors = ButtonDefaults.buttonColors(containerColor = if(isQuiz) Color.Gray else PrimaryPink)) {
                Text(if(isQuiz) "退出默写" else "默写挑战")
            }
        }
    }
}

@Composable
fun HandwritingView(onBack: () -> Unit) {
    var currentType by remember { mutableStateOf("goyuon") }
    val listToShow = when(currentType) {
        "dakuon" -> NihongoData.dakuonList
        "youon" -> NihongoData.youonList
        else -> NihongoData.seionList
    }
    var idx by remember(currentType) { mutableIntStateOf(0) }
    if (listToShow.isEmpty()) return
    val curHiragana = listToShow[idx]
    val curKatakana = if (currentType == "goyuon" && NihongoData.katakanaList.size > idx) NihongoData.katakanaList[idx] else null
    val paths = remember(curHiragana, currentType) { mutableStateListOf<Offset>() }
    Column(modifier = Modifier.fillMaxSize().background(Color.White)) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
            Text("五十音全体系", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        }
        TabRow(selectedTabIndex = if(currentType=="goyuon") 0 else if(currentType=="dakuon") 1 else 2, containerColor = Color.White, contentColor = PrimaryPink) {
            Tab(selected = currentType == "goyuon", onClick = { currentType = "goyuon" }, text = { Text("五十音") })
            Tab(selected = currentType == "dakuon", onClick = { currentType = "dakuon" }, text = { Text("浊音") })
            Tab(selected = currentType == "youon", onClick = { currentType = "youon" }, text = { Text("拗音") })
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            itemsIndexed(listToShow) { i, k ->
                Box(modifier = Modifier.padding(8.dp).size(56.dp).background(if(idx == i) PrimaryPink else SoftBg, CircleShape).clickable { idx = i }, contentAlignment = Alignment.Center) {
                    Text(k.char, color = if(idx == i) Color.White else TextDeep, fontWeight = FontWeight.Bold)
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(modifier = Modifier.size(320.dp).shadow(12.dp, RoundedCornerShape(32.dp)), color = Color.White, shape = RoundedCornerShape(32.dp)) {
                Box {
                    Text(curHiragana.char, modifier = Modifier.align(Alignment.Center), fontSize = if(currentType == "youon") 100.sp else 180.sp, color = Color.Black.copy(alpha = 0.04f))
                    if (curKatakana != null) Text(curKatakana.char, modifier = Modifier.align(Alignment.TopEnd).padding(30.dp), fontSize = 60.sp, color = DeepOrange.copy(alpha = 0.15f), fontWeight = FontWeight.Bold)
                    Canvas(modifier = Modifier.fillMaxSize().pointerInput(curHiragana, currentType) { detectDragGestures { change, _ -> change.consume(); paths.add(change.position) } }) { paths.forEach { drawCircle(PrimaryPink, radius = 10f, center = it) } }
                }
            }
            FloatingActionButton(onClick = { paths.clear() }, modifier = Modifier.align(Alignment.BottomEnd).padding(40.dp), containerColor = TextDeep, contentColor = Color.White) { Icon(Icons.Default.Refresh, null) }
        }
        Surface(modifier = Modifier.fillMaxWidth(), color = SoftBg, shape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)) {
            Column(modifier = Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(curHiragana.pinyin, color = PrimaryPink, fontWeight = FontWeight.Bold, fontSize = 32.sp)
                    if (curKatakana != null) { Spacer(Modifier.width(8.dp)); Text("(${curKatakana.char})", color = DeepOrange, fontSize = 20.sp) }
                }
                Spacer(modifier = Modifier.height(12.dp)); Text("谐音：${curHiragana.hanzi}", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = TextDeep)
            }
        }
    }
}

@Composable
fun MyFavoriteView(listState: LazyListState, onSelect: (Int) -> Unit) {
    val context = LocalContext.current
    val favWords = remember { FavoriteManager.getFavList(context) }
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("我的收藏", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = TextDeep)
        Spacer(modifier = Modifier.height(20.dp))
        if (favWords.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("还没有收藏的单词", color = Color.Gray) }
        else {
            LazyColumn(state = listState) {
                itemsIndexed(favWords) { idx, item ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onSelect(idx) }) { ListItem(headlineContent = { Text(item.kanji) }, supportingContent = { Text("${item.kana}") }) }
                }
            }
        }
    }
}

@Composable
fun GrammarListView(listState: LazyListState, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
            Text("N5 核心语法", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(16.dp)) {
            items(NihongoData.grammarList) { grammar ->
                Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), colors = CardDefaults.cardColors(containerColor = CardWhite), elevation = CardDefaults.cardElevation(2.dp)) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(grammar.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = GrammarBlue)
                        Spacer(Modifier.height(8.dp))
                        Surface(color = SoftBg, shape = RoundedCornerShape(8.dp)) { Text("公式：${grammar.formula}", modifier = Modifier.padding(8.dp), fontSize = 14.sp, color = TextDeep) }
                        Spacer(Modifier.height(12.dp)); Text(grammar.meaning, fontSize = 16.sp, color = TextDeep)
                        Divider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp)
                        Text(grammar.exampleJp, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = PrimaryPink)
                        Text(grammar.exampleCn, fontSize = 14.sp, color = Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
fun ModernCard(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth().height(110.dp).clickable { onClick() }.shadow(4.dp, RoundedCornerShape(24.dp)), shape = RoundedCornerShape(24.dp), color = CardWhite) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(50.dp).background(color.copy(alpha = 0.1f), CircleShape), contentAlignment = Alignment.Center) { Icon(icon, null, tint = color, modifier = Modifier.size(24.dp)) }
            Spacer(modifier = Modifier.width(16.dp))
            Column { Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextDeep); Text(sub, fontSize = 13.sp, color = Color.Gray) }
        }
    }
}