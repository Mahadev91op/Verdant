package com.example.data

import kotlin.math.ceil

data class GardenSpatialItem(
    val id: String,
    val sectionIndex: Int,
    val gridX: Float,
    val gridY: Float,
    val species: String,
    val treeXp: Long = 0L,
    val isDecoration: Boolean = false
)

data class GardenViewportBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float
)

data class GardenSectionPage(
    val sectionIndex: Int,
    val totalSections: Int,
    val items: List<GardenSpatialItem>,
    val totalItemsInGarden: Int
)

/**
 * Pure scalable garden spatial culling & section-pagination engine.
 * Designed so multi-year gardens with thousands of historical trees and decorations
 * only pass the visible viewport slice to Compose Canvas / LazyGrid without OOM or frame drops.
 */
object GardenViewportEngine {

    const val DEFAULT_SECTION_SIZE = 9
    const val DEFAULT_MAX_VISIBLE_DRAW_NODES = 64

    fun visibleItemsInViewport(
        allItems: List<GardenSpatialItem>,
        viewport: GardenViewportBounds,
        maxDrawNodes: Int = DEFAULT_MAX_VISIBLE_DRAW_NODES
    ): List<GardenSpatialItem> {
        if (allItems.isEmpty() || maxDrawNodes <= 0) return emptyList()
        val result = ArrayList<GardenSpatialItem>(minOf(allItems.size, maxDrawNodes))
        for (i in allItems.indices) {
            val item = allItems[i]
            if (item.gridX in viewport.minX..viewport.maxX &&
                item.gridY in viewport.minY..viewport.maxY
            ) {
                result.add(item)
                if (result.size >= maxDrawNodes) break
            }
        }
        return result
    }

    fun getSectionPage(
        allItems: List<GardenSpatialItem>,
        sectionIndex: Int,
        sectionSize: Int = DEFAULT_SECTION_SIZE
    ): GardenSectionPage {
        val safeSize = sectionSize.coerceAtLeast(1)
        val totalSections = maxOf(1, ceil(allItems.size.toDouble() / safeSize.toDouble()).toInt())
        val clampedSection = sectionIndex.coerceIn(0, totalSections - 1)
        val start = clampedSection * safeSize
        val end = minOf(start + safeSize, allItems.size)
        val slice = if (start < allItems.size) allItems.subList(start, end) else emptyList()
        return GardenSectionPage(
            sectionIndex = clampedSection,
            totalSections = totalSections,
            items = slice,
            totalItemsInGarden = allItems.size
        )
    }

    fun fromGardenPlots(plots: List<GardenPlot>, placedDecorations: List<String> = emptyList()): List<GardenSpatialItem> {
        val plotItems = plots.sortedBy { it.plotIndex }.map { plot ->
            val idx = plot.plotIndex.toInt().coerceAtLeast(0)
            GardenSpatialItem(
                id = plot.id.ifBlank { "plot_$idx" },
                sectionIndex = idx / DEFAULT_SECTION_SIZE,
                gridX = (idx % 3).toFloat(),
                gridY = ((idx % DEFAULT_SECTION_SIZE) / 3).toFloat(),
                species = plot.species,
                treeXp = plot.treeXp,
                isDecoration = false
            )
        }
        val decoItems = placedDecorations.mapIndexed { idx, deco ->
            GardenSpatialItem(
                id = "deco_${deco}_$idx",
                sectionIndex = idx / DEFAULT_SECTION_SIZE,
                gridX = (idx % 3).toFloat() + 0.5f,
                gridY = ((idx % DEFAULT_SECTION_SIZE) / 3).toFloat() + 0.5f,
                species = deco,
                treeXp = 0L,
                isDecoration = true
            )
        }
        return plotItems + decoItems
    }
}

data class RankedLeaderboardItem(
    val rank: Int,
    val entry: LeaderboardEntry,
    val metricValue: Long
)

/**
 * Deterministic, deduplicated leaderboard ranking & pagination engine.
 * Guarantees consistent tie-breaking and zero duplicate user entries across 1,000+ users.
 */
object LeaderboardRankingEngine {

    fun rankAndPaginate(
        rawEntries: List<LeaderboardEntry>,
        metricSelector: (LeaderboardEntry) -> Long,
        page: Int = 0,
        pageSize: Int = 25
    ): List<RankedLeaderboardItem> {
        // Deduplicate by userId (preferring entry with highest allTimeXp) and exclude hidden profiles
        val deduped = LinkedHashMap<String, LeaderboardEntry>(rawEntries.size)
        for (entry in rawEntries) {
            if (!entry.publicVisible) continue
            val key = entry.userId.ifBlank { entry.id }
            if (key.isBlank()) continue
            val existing = deduped[key]
            if (existing == null || entry.allTimeXp >= existing.allTimeXp) {
                deduped[key] = entry
            }
        }

        val sorted = deduped.values.sortedWith(
            compareByDescending<LeaderboardEntry> { metricSelector(it) }
                .thenByDescending { it.allTimeXp }
                .thenByDescending { it.activeDayCount }
                .thenBy { it.userId.ifBlank { it.id } }
        )

        val safePageSize = pageSize.coerceAtLeast(1)
        val start = (page.coerceAtLeast(0)) * safePageSize
        if (start >= sorted.size) return emptyList()
        val end = minOf(start + safePageSize, sorted.size)

        // Standard competition ranking (ties share same rank, e.g. 1, 2, 2, 4)
        var currentRank = 1
        val ranked = ArrayList<RankedLeaderboardItem>(end - start)
        var prevMetric: Long? = null
        for (i in sorted.indices) {
            val item = sorted[i]
            val metric = metricSelector(item)
            if (prevMetric != null && metric < prevMetric) {
                currentRank = i + 1
            }
            prevMetric = metric
            if (i in start until end) {
                ranked.add(RankedLeaderboardItem(rank = currentRank, entry = item, metricValue = metric))
            }
            if (i >= end) break
        }
        return ranked
    }
}
