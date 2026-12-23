package com.karl.kkmusic.data.remote.catalog

import com.karl.kkmusic.domain.model.Track

/**
 * 多个曲库结果合并后的排序和去重。
 */
object CatalogRanking {

    private val NON_WORD = Regex("""[\s\p{Punct}·・。，、！？「」『』（）【】《》\-_~]+""")

    /** 统一成小写 + 简体，方便比较 */
    fun fold(text: String): String = ChineseVariants.toSimplified(text.trim().lowercase())

    /** 同一首歌在不同曲库里可能都有，用「歌名 + 歌手」去重 */
    fun dedupeKey(t: Track): String {
        val title = NON_WORD.replace(fold(t.title), "")
        val artist = NON_WORD.replace(fold(t.artist), "")
        return "$title|$artist"
    }

    /**
     * 按相关度排序：歌名命中 > 歌手命中 > 专辑命中 > 多个词都命中 > 部分命中。
     * 中文搜索时，如果已经有足够多真正命中的结果，就把那些只是沾边的杂曲去掉。
     */
    fun rank(query: String, tracks: List<Track>): List<Track> {
        val q = fold(query)
        if (q.isBlank()) return tracks
        val tokens = q.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val hasCjkQuery = ChineseVariants.containsCjk(q) && q.length >= 2

        val scored = tracks.mapIndexed { idx, t ->
            val titleL = fold(t.title)
            val artistL = fold(t.artist)
            val albumL = fold(t.album)
            val score = when {
                titleL == q || artistL == q -> 120
                titleL.contains(q) -> 100
                artistL.contains(q) -> 90
                albumL.contains(q) -> 75
                tokens.size > 1 && tokens.all { tok -> titleL.contains(tok) || artistL.contains(tok) } -> 65
                !hasCjkQuery && tokens.any { tok -> titleL.contains(tok) || artistL.contains(tok) } -> 40
                else -> 10
            }
            Triple(score, idx, t)
        }

        val relevant = scored.filter { it.first >= 40 }
        val finalList = if (relevant.size >= 3) relevant else scored
        return finalList
            .sortedWith(compareByDescending<Triple<Int, Int, Track>> { it.first }.thenBy { it.second })
            .map { it.third }
            .distinctBy { it.id }
    }

    /**
     * 合并多个曲库：先交替穿插（让每个来源都能排到前面），再排序去重。
     */
    fun mergeRankDedupe(query: String, perSource: List<List<Track>>): List<Track> {
        val interleaved = ArrayList<Track>(perSource.sumOf { it.size })
        val maxLen = perSource.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            perSource.forEach { list -> list.getOrNull(i)?.let(interleaved::add) }
        }
        val ranked = if (query.isBlank()) interleaved.distinctBy { it.id } else rank(query, interleaved)
        return ranked.distinctBy { dedupeKey(it) }
    }
}
