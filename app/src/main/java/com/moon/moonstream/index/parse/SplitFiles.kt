package com.moon.moonstream.index.parse

import com.moon.moonstream.index.db.StreamFileEntity

/**
 * Split-file (.001, .002, …) grouping — shared by the in-app player, the
 * Detail screen and the addon server so all three join the same way.
 *
 * A split is a single video chopped into numbered byte ranges (HJSplit-style
 * raw splits, NOT 7-Zip archives — those are compressed and cannot stream).
 * Parts share a base name (the file name with the .NNN suffix stripped) and
 * the same season/episode. Part order is NUMERIC (.2 before .10), not
 * lexicographic — plain filename sorting puts .10 before .2.
 */
object SplitFiles {
    /** Trailing split suffix: `.001`, `.mkv.001`, `.mp4.002`, … */
    private val splitSuffix = Regex("""(?i)\.0*\d{1,3}$""")

    /** The trailing part number, if any. */
    private val partNumberRe = Regex("""(?i)0*(\d{1,3})$""")

    fun isSplitPart(fileName: String): Boolean = splitSuffix.containsMatchIn(fileName)

    /** File name with the split suffix removed (`Movie.mkv.001` → `Movie.mkv`). */
    fun baseName(fileName: String): String = splitSuffix.replace(fileName, "")

    fun partNumber(fileName: String): Int? =
        partNumberRe.find(fileName)?.groupValues?.get(1)?.toIntOrNull()

    /** Parts in play order: numeric part number first, file name as tiebreak. */
    fun sortParts(files: List<StreamFileEntity>): List<StreamFileEntity> =
        files.sortedWith(
            compareBy({ partNumber(it.fileName) ?: Int.MAX_VALUE }, { it.fileName }),
        )

    /**
     * The full part sequence for [file] within [files], in play order — or
     * just [file] when it isn't a split part, or when no siblings are in
     * the list (a lone .001 plays as the single part it is).
     */
    fun sequenceFor(files: List<StreamFileEntity>, file: StreamFileEntity): List<StreamFileEntity> {
        if (!isSplitPart(file.fileName)) return listOf(file)
        val base = baseName(file.fileName)
        val candidates = files.filter { f ->
            baseName(f.fileName) == base &&
                f.season == file.season && f.episode == file.episode
        }
        // Parts of one upload normally share a channel. Keep that set first
        // so two different releases with the same base name never join into
        // one corrupt stream.
        val sameChannel = onePartPerNumber(
            candidates.filter { it.channelId == file.channelId },
            file,
        )
        if (sameChannel.size > 1) return sortParts(sameChannel)
        val seq = onePartPerNumber(candidates, file)
        return if (seq.size > 1) sortParts(seq) else listOf(file)
    }

    /**
     * Keep one file per part number. When two uploads share a name, prefer
     * the selected file and parts from the same channel / near its message
     * id so one complete upload is chosen instead of a mix of both.
     */
    private fun onePartPerNumber(
        files: List<StreamFileEntity>,
        prefer: StreamFileEntity?,
    ): List<StreamFileEntity> =
        files.groupBy { partNumber(it.fileName) ?: Int.MAX_VALUE }.values.mapNotNull { group ->
            if (prefer != null) {
                group.firstOrNull { it.id == prefer.id }?.let { return@mapNotNull it }
                val sameChannel = group.filter { it.channelId == prefer.channelId }
                val pool = if (sameChannel.isNotEmpty()) sameChannel else group
                pool.minByOrNull { kotlin.math.abs(it.messageId - prefer.messageId) }
            } else {
                group.minByOrNull { it.id }
            }
        }

    /**
     * Groups [files] for the Detail screen: the parts of one split
     * file (same base name + season + episode) become one group, in
     * play order; everything else stays a group of one. Order is the
     * input order — a group sits where its first part sat. A lone
     * .001 (no siblings in the list) stays a single, like
     * sequenceFor.
     */
    fun groupFiles(files: List<StreamFileEntity>): List<List<StreamFileEntity>> {
        val buckets = files.filter { isSplitPart(it.fileName) }
            .groupBy { Triple(baseName(it.fileName), it.season, it.episode) }
            .filterValues { it.size > 1 }
            .mapValues { (_, bucket) -> splitSets(bucket) }
        val groupOf = mutableMapOf<Long, List<StreamFileEntity>>()
        buckets.values.flatten().forEach { g -> g.forEach { groupOf[it.id] = g } }
        val emitted = mutableSetOf<Long>()
        val out = mutableListOf<List<StreamFileEntity>>()
        for (f in files) {
            if (!isSplitPart(f.fileName)) {
                out.add(listOf(f))
                continue
            }
            val run = groupOf[f.id]
            if (run == null) {
                out.add(listOf(f)) // lone part, no siblings here
                continue
            }
            if (emitted.add(run.first().id)) out.add(run)
        }
        return out
    }

    /**
     * Split one bucket into playable sets. If every part number is unique,
     * all parts form one stream (also covers cross-channel split links).
     * When part numbers repeat, separate the uploads by channel instead of
     * mixing them into one corrupt sequence.
     */
    private fun splitSets(bucket: List<StreamFileEntity>): List<List<StreamFileEntity>> {
        val numbers = bucket.mapNotNull { partNumber(it.fileName) }
        if (numbers.size == bucket.size && numbers.toSet().size == numbers.size) {
            return listOf(sortParts(bucket))
        }
        return bucket.groupBy { it.channelId }.values.map { byChannel ->
            val picked = onePartPerNumber(byChannel, null)
            sortParts(if (picked.isNotEmpty()) picked else byChannel)
        }
    }
}
