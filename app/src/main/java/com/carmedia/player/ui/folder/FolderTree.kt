package com.carmedia.player.ui.folder

/**
 * P04-05: folder tree of one storage, built from the folders that directly hold media
 * ("Music/Nhac Tre" -> 4). Intermediate folders without media of their own still appear;
 * [total] counts media in the whole subtree. Pure, unit-tested.
 */
class FolderTree private constructor(private val nodes: Map<String, Node>) {
    data class Node(val path: String, val name: String, val direct: Int, val total: Int, val children: List<String>)

    val root: Node get() = nodes.getValue("")
    operator fun get(path: String): Node? = nodes[path]
    fun children(path: String): List<Node> = nodes[path]?.children.orEmpty().map(nodes::getValue)

    companion object {
        fun parent(path: String): String = path.substringBeforeLast('/', "")
        fun name(path: String): String = path.substringAfterLast('/')

        /** "a/b/c" -> ["", "a", "a/b", "a/b/c"] */
        fun chain(path: String): List<String> {
            if (path.isEmpty()) return listOf("")
            val parts = path.split('/')
            return listOf("") + parts.indices.map { parts.subList(0, it + 1).joinToString("/") }
        }

        fun build(counts: Map<String, Int>): FolderTree {
            val direct = HashMap<String, Int>()
            val total = HashMap<String, Int>()
            val children = HashMap<String, MutableSet<String>>()
            total[""] = 0
            counts.forEach { (raw, n) ->
                val path = raw.trim('/')
                direct[path] = (direct[path] ?: 0) + n
                val chain = chain(path)
                chain.forEach { total[it] = (total[it] ?: 0) + n }
                chain.zipWithNext { p, c -> children.getOrPut(p) { HashSet() }.add(c) }
            }
            val nodes = total.keys.associateWith { p ->
                Node(
                    path = p,
                    name = name(p),
                    direct = direct[p] ?: 0,
                    total = total.getValue(p),
                    children = children[p].orEmpty().sortedWith(String.CASE_INSENSITIVE_ORDER),
                )
            }
            return FolderTree(nodes)
        }
    }
}
