package com.karl.kkmusic.data.remote.catalog

import com.karl.kkmusic.domain.model.Track

/**
 * 在线开放曲库的统一接口。
 *
 * 每个曲库（Audius / Openverse / Internet Archive ...）各自实现这个接口，
 * 然后在 KkMusicApp.catalogSources 里登记一行即可参与搜索。
 * 以后某个曲库失效，只要从那个列表里删掉对应那一行，其余代码都不用动。
 */
interface OpenCatalogSource {
    /** 稳定的内部 id，用于记录每个来源的加载状态 */
    val id: String

    /** 显示给用户看的短名字 */
    val displayName: String

    /** 按关键词搜索，返回可直接播放的曲目 */
    suspend fun search(query: String): Result<List<Track>>
}
