package app.subwaysurfcity.patches.backport

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A Unity serialized file (format 22, little endian, with type trees), as stored inside an AssetBundle.
 * Objects can be read through their type trees, replaced and added; [write] rebuilds the file.
 */
internal class SerializedFile(private val b: ByteArray) {
    class TypeNode(val type: String, val name: String, val size: Int, val meta: Int, val level: Int) {
        val children = ArrayList<TypeNode>()
        val aligned get() = meta and 0x4000 != 0
        fun child(name: String) = children.firstOrNull { it.name == name }

        /** Structure without names of leaves' values, to compare layouts between versions. */
        fun signature(): String = "$type $name $meta(" + children.joinToString(",") { it.signature() } + ")"
    }

    class Type(val classId: Int, val scriptIndex: Int, val root: TypeNode?)
    class Obj(val pathId: Long, var typeIndex: Int, var data: ByteArray)

    class PPtr(val fileId: Int, val pathId: Long)

    /** A MonoBehaviour field value that is an AssetReference: its GUID. */
    class Ref(val guid: String)

    private val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
    val types = ArrayList<Type>()
    val objects = ArrayList<Obj>()
    val externals = ArrayList<String>()

    private val headerEnd = 48
    private val objectTableAt: Int
    private val objectTableEnd: Int
    private val metadataEnd: Int

    init {
        require(ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN).getInt(8) == 22) { "Only serialized file format 22 is supported" }
        val be = ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN)
        val metadataSize = be.getInt(20)
        val dataOffset = be.getLong(32).toInt()
        require(b[16].toInt() == 0) { "Big-endian serialized files are not supported" }
        metadataEnd = headerEnd + metadataSize
        var p = headerEnd
        p = cstrEnd(p) // unity version
        p += 4 // platform
        val typeTrees = b[p].toInt() != 0; p += 1
        require(typeTrees) { "The bundle has no type trees" }
        val typeCount = bb.getInt(p); p += 4
        repeat(typeCount) { p = readType(p, ref = false) }
        objectTableAt = p
        val objectCount = bb.getInt(p); p += 4
        repeat(objectCount) {
            p = (p + 3) and 3.inv()
            val pathId = bb.getLong(p)
            val start = bb.getLong(p + 8).toInt()
            val size = bb.getInt(p + 16)
            val typeIndex = bb.getInt(p + 20)
            p += 24
            objects += Obj(pathId, typeIndex, b.copyOfRange(dataOffset + start, dataOffset + start + size))
        }
        objectTableEnd = p
        val scriptCount = bb.getInt(p); p += 4
        repeat(scriptCount) { p = ((p + 3) and 3.inv()) + 12 }
        val externalCount = bb.getInt(p); p += 4
        repeat(externalCount) {
            p = cstrEnd(p) + 16 + 4
            val end = cstrEnd(p)
            externals += String(b, p, end - 1 - p, Charsets.UTF_8)
            p = end
        }
    }

    private fun cstrEnd(at: Int): Int { var p = at; while (b[p].toInt() != 0) p++; return p + 1 }

    private fun readType(at: Int, ref: Boolean): Int {
        var p = at
        val classId = bb.getInt(p)
        val scriptIndex = bb.getShort(p + 5).toInt()
        p += 7
        if (ref || classId == 114 || scriptIndex >= 0) p += 16
        p += 16
        val nodeCount = bb.getInt(p)
        val stringSize = bb.getInt(p + 4)
        p += 8
        val strings = p + nodeCount * 32
        fun str(offset: Int): String {
            if (offset < 0) {
                val o = offset and 0x7FFFFFFF
                var e = o; while (COMMON[e].toInt() != 0) e++
                return String(COMMON, o, e - o, Charsets.US_ASCII)
            }
            var e = strings + offset; while (b[e].toInt() != 0) e++
            return String(b, strings + offset, e - strings - offset, Charsets.UTF_8)
        }
        val nodes = (0 until nodeCount).map { i ->
            val q = p + 32 * i
            TypeNode(str(bb.getInt(q + 4)), str(bb.getInt(q + 8)), bb.getInt(q + 12), bb.getInt(q + 20), b[q + 2].toInt() and 0xFF)
        }
        val stack = ArrayList<TypeNode>()
        for (n in nodes) {
            while (stack.isNotEmpty() && stack.last().level >= n.level) stack.removeAt(stack.size - 1)
            stack.lastOrNull()?.children?.add(n)
            stack += n
        }
        p = strings + stringSize
        if (!ref) p += 4 + 4 * bb.getInt(p) else repeat(3) { p = cstrEnd(p) }
        types += Type(classId, scriptIndex, nodes.firstOrNull())
        return p
    }

    fun obj(pathId: Long) = objects.firstOrNull { it.pathId == pathId }
    fun tree(o: Obj) = types[o.typeIndex].root ?: error("No type tree for object ${o.pathId}")

    // ---- reading values through a type tree ----

    /** Reads [o] into maps / lists / primitives; PPtrs become [PPtr], AssetReferences [Ref]. */
    fun read(o: Obj): Map<String, Any?> = ValueReader(o.data, tree(o)).value() as Map<String, Any?>

    /** Byte ranges of the top-level fields of [o]'s data, as (start, end), alignment padding included. */
    fun fieldRanges(o: Obj, root: TypeNode = tree(o)): LinkedHashMap<String, IntArray> {
        val r = ValueReader(o.data, root)
        val out = LinkedHashMap<String, IntArray>()
        for (c in root.children) {
            val start = r.p
            r.read(c)
            out[c.name] = intArrayOf(start, r.p)
        }
        require(r.p == o.data.size) { "Type tree does not match object ${o.pathId} (${r.p} of ${o.data.size} bytes)" }
        return out
    }

    private class ValueReader(val d: ByteArray, val root: TypeNode) {
        val bb: ByteBuffer = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN)
        var p = 0

        fun align() { p = (p + 3) and 3.inv() }
        fun value(): Any? = read(root)

        fun read(n: TypeNode): Any? {
            val v = readInner(n)
            if (n.aligned) align()
            return v
        }

        private fun readInner(n: TypeNode): Any? {
            when (n.type) {
                "string" -> {
                    val len = bb.getInt(p); p += 4
                    val s = String(d, p, len, Charsets.UTF_8); p += len
                    align(); return s
                }
                "TypelessData" -> { val len = bb.getInt(p); p += 4 + len; return null }
            }
            val array = n.children.firstOrNull()?.takeIf { it.type == "Array" } ?: n.takeIf { it.type == "Array" }
            if (array != null) {
                val count = bb.getInt(p); p += 4
                val el = array.children[1]
                val list = if (el.children.isEmpty() && el.size == 1) { p += count; emptyList() }
                else List(count) { read(el) }
                if (array !== n && array.aligned) align()
                return list
            }
            if (n.children.isEmpty()) {
                val v: Any = when (n.size) {
                    1 -> d[p].toInt()
                    2 -> bb.getShort(p).toInt()
                    4 -> if (n.type == "float") bb.getFloat(p) else bb.getInt(p)
                    8 -> if (n.type == "double") bb.getDouble(p) else bb.getLong(p)
                    else -> error("Unknown primitive ${n.type} ${n.size}")
                }
                p += n.size
                return v
            }
            val map = LinkedHashMap<String, Any?>()
            for (c in n.children) map[c.name] = read(c)
            if (n.type.startsWith("PPtr<")) return PPtr((map["m_FileID"] as Int), map["m_PathID"] as Long)
            if (map.containsKey("m_AssetGUID")) return Ref(map["m_AssetGUID"] as String)
            return map
        }
    }

    // ---- writing ----

    /**
     * Data for an object of layout [target] built from [source]'s data (layout [sourceTree]): each top-level
     * field comes from [overrides] when given, else from the source field of the same name and layout.
     */
    fun convert(sourceFile: SerializedFile, source: Obj, target: TypeNode, overrides: Map<String, ByteArray> = emptyMap()): ByteArray {
        val sourceTree = sourceFile.tree(source)
        val ranges = sourceFile.fieldRanges(source, sourceTree)
        val out = ByteArrayOutputStream()
        for (c in target.children) {
            val bytes = overrides[c.name] ?: run {
                val s = sourceTree.child(c.name) ?: error("${c.name} has no value in the donor and no default")
                require(s.signature() == c.signature()) { "Field ${c.name} changed layout between the versions" }
                val r = ranges.getValue(c.name)
                source.data.copyOfRange(r[0], r[1])
            }
            out.write(bytes)
            if (c.aligned) while (out.size() % 4 != 0) out.write(0)
        }
        return out.toByteArray()
    }

    fun write(): ByteArray {
        objects.sortBy { it.pathId }
        val table = ByteArrayOutputStream()
        val data = ByteArrayOutputStream()
        table.write(le32(objects.size))
        var pos = objectTableAt + 4
        for (o in objects) {
            while (pos % 4 != 0) { table.write(0); pos++ }
            while (data.size() % 8 != 0) data.write(0)
            val e = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
                .putLong(o.pathId).putLong(data.size().toLong()).putInt(o.data.size).putInt(o.typeIndex).array()
            table.write(e); pos += 24
            data.write(o.data)
        }
        val meta = ByteArrayOutputStream()
        meta.write(b, headerEnd, objectTableAt - headerEnd)
        meta.write(table.toByteArray())
        meta.write(b, objectTableEnd, metadataEnd - objectTableEnd)
        val metaBytes = meta.toByteArray()
        val dataOffset = (headerEnd + metaBytes.size + 15) and 15.inv()
        val out = ByteArray(dataOffset + data.size())
        System.arraycopy(b, 0, out, 0, headerEnd)
        System.arraycopy(metaBytes, 0, out, headerEnd, metaBytes.size)
        System.arraycopy(data.toByteArray(), 0, out, dataOffset, data.size())
        ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
            .putInt(20, metaBytes.size).putLong(24, out.size.toLong()).putLong(32, dataOffset.toLong())
        return out
    }

    companion object {
        fun le32(v: Int): ByteArray = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
        fun pptr(fileId: Int, pathId: Long): ByteArray =
            ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).putInt(fileId).putLong(pathId).array()

        /** Unity's shared type-tree string table (offsets with the top bit set point here). */
        private val COMMON: ByteArray = listOf(
            "AABB", "AnimationClip", "AnimationCurve", "AnimationState", "Array", "Base", "BitField", "bitset", "bool",
            "char", "ColorRGBA", "Component", "data", "deque", "double", "dynamic_array", "FastPropertyName", "first",
            "float", "Font", "GameObject", "Generic Mono", "GradientNEW", "GUID", "GUIStyle", "int", "list", "long long",
            "map", "Matrix4x4f", "MdFour", "MonoBehaviour", "MonoScript", "m_ByteSize", "m_Curve",
            "m_EditorClassIdentifier", "m_EditorHideFlags", "m_Enabled", "m_ExtensionPtr", "m_GameObject", "m_Index",
            "m_IsArray", "m_IsStatic", "m_MetaFlag", "m_Name", "m_ObjectHideFlags", "m_PrefabInternal",
            "m_PrefabParentObject", "m_Script", "m_StaticEditorFlags", "m_Type", "m_Version", "Object", "pair",
            "PPtr<Component>", "PPtr<GameObject>", "PPtr<Material>", "PPtr<MonoBehaviour>", "PPtr<MonoScript>",
            "PPtr<Object>", "PPtr<Prefab>", "PPtr<Sprite>", "PPtr<TextAsset>", "PPtr<Texture>", "PPtr<Texture2D>",
            "PPtr<Transform>", "Prefab", "Quaternionf", "Rectf", "RectInt", "RectOffset", "second", "set", "short",
            "size", "SInt16", "SInt32", "SInt64", "SInt8", "staticvector", "string", "TextAsset", "TextMesh",
            "Texture", "Texture2D", "Transform", "TypelessData", "UInt16", "UInt32", "UInt64", "UInt8",
            "unsigned int", "unsigned long long", "unsigned short", "vector", "Vector2f", "Vector3f", "Vector4f",
            "m_ScriptingClassIdentifier", "Gradient", "Type*", "int2_storage", "int3_storage", "BoundsInt",
            "m_CorrespondingSourceObject", "m_PrefabInstance", "m_PrefabAsset", "FileSize", "Hash128",
            "RenderingLayerMask",
        ).joinToString("") { it + "\u0000" }.toByteArray(Charsets.US_ASCII)
    }
}
