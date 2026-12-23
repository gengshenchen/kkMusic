package com.karl.kkmusic.data.remote.catalog

/**
 * 常见繁简字互转（只收录歌名、歌手名里高频出现的字）。
 * 用途：
 * 1. 排序时把「周杰倫」和「周杰伦」当成同一个词；
 * 2. 搜中文时顺便用繁体再搜一遍，台湾/香港上传的歌也能搜到。
 */
object ChineseVariants {

    private const val TRADITIONAL =
        "倫傑陳鄧麗張學華國東風樂愛聲語臺灣門間長雲夢憶戀鄉島寶與電話這個們來時說讓為聽見開關點經紅綠藍黃無後從飛馬魚鳥龍齊葉劉吳孫楊趙錢鄭謝蘇羅許韓馮蕭譚鍾陸盧顏戰殤髮蘭鐵淚從憂傷寫燈輕應過遠還記錄詞曲蓮鳳隱藏給轉帶溫暖實現邊頭塵歲雙們親問題萬聖誕歡樣誰當獨盡鐘員頻線車東鳴濤號連淺專輯"
    private const val SIMPLIFIED =
        "伦杰陈邓丽张学华国东风乐爱声语台湾门间长云梦忆恋乡岛宝与电话这个们来时说让为听见开关点经红绿蓝黄无后从飞马鱼鸟龙齐叶刘吴孙杨赵钱郑谢苏罗许韩冯萧谭钟陆卢颜战殇发兰铁泪从忧伤写灯轻应过远还记录词曲莲凤隐藏给转带温暖实现边头尘岁双们亲问题万圣诞欢样谁当独尽钟员频线车东鸣涛号连浅专辑"

    private val toSimplifiedMap: Map<Char, Char>
    private val toTraditionalMap: Map<Char, Char>

    /** 这几个简体字对应多个繁体写法（台/臺、发/發/髮、后/後），转繁体时保持原样 */
    private const val KEEP_WHEN_TO_TRADITIONAL = "台发后"

    init {
        val ts = HashMap<Char, Char>()
        val st = HashMap<Char, Char>()
        val n = minOf(TRADITIONAL.length, SIMPLIFIED.length)
        for (i in 0 until n) {
            val t = TRADITIONAL[i]
            val s = SIMPLIFIED[i]
            if (t == s) continue
            ts.putIfAbsent(t, s)
            if (s !in KEEP_WHEN_TO_TRADITIONAL) st.putIfAbsent(s, t)
        }
        toSimplifiedMap = ts
        toTraditionalMap = st
    }

    fun toSimplified(text: String): String =
        buildString(text.length) { text.forEach { append(toSimplifiedMap[it] ?: it) } }

    fun toTraditional(text: String): String =
        buildString(text.length) { text.forEach { append(toTraditionalMap[it] ?: it) } }

    fun containsCjk(text: String): Boolean = text.any { it.code in 0x4E00..0x9FFF }
}
