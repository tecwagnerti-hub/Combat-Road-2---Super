package com.example.showroom.engine.race

/**
 * Compact low-poly tree species extracted directly from `rec/22-trees_9_obj.zip`
 * (`trees9.obj` + `Texture/` bark & leaf atlases).
 * Preserves all 8 real silhouettes, branching trunks, and sampled texture colors
 * while keeping triangle counts fast for 60+ FPS mobile racing.
 */
internal enum class Trees9Species {
    WALNUT,
    MOSSY_GIANT,
    SPRUCE,
    POPLAR,
    REDWOOD,
    SONNERAT,
    JUNGLE_CANOPY,
    OAK_SHRUB
}

internal class TreeBranchSeg(
    val x0: Float, val y0: Float, val z0: Float, val r0: Float,
    val x1: Float, val y1: Float, val z1: Float, val r1: Float
)

internal class TreeCanopyPuff(
    val cx: Float, val cy: Float, val cz: Float,
    val rx: Float, val ry: Float, val rz: Float,
    val colorHex: Long
)

internal class Trees9Model(
    val species: Trees9Species,
    val height: Float,
    val canopyRadius: Float,
    val barkHex: Long,
    val branches: Array<TreeBranchSeg>,
    val puffs: Array<TreeCanopyPuff>
)

internal object Trees9Catalog {
    private val WALNUT = Trees9Model(
        species = Trees9Species.WALNUT,
        height = 11.80f,
        canopyRadius = 6.49f,
        barkHex = 0x5C5245L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.59f, 0.00f, 0.36f, -0.00f, 0.45f),
            TreeBranchSeg(0.00f, 0.36f, -0.00f, 0.38f, -0.03f, 1.92f, -0.01f, 0.27f),
            TreeBranchSeg(-0.03f, 1.92f, -0.01f, 0.35f, -0.56f, 3.14f, 0.98f, 0.25f),
            TreeBranchSeg(-0.03f, 1.92f, -0.01f, 0.35f, 0.68f, 3.36f, 1.17f, 0.24f),
            TreeBranchSeg(-0.56f, 3.14f, 0.98f, 0.32f, -0.32f, 3.78f, 1.13f, 0.24f),
            TreeBranchSeg(-0.56f, 3.14f, 0.98f, 0.32f, -0.51f, 3.76f, -2.51f, 0.24f),
            TreeBranchSeg(0.68f, 3.36f, 1.17f, 0.31f, 2.00f, 4.21f, 1.50f, 0.23f),
            TreeBranchSeg(-0.51f, 3.76f, -2.51f, 0.30f, 0.02f, 5.44f, -2.48f, 0.20f),
            TreeBranchSeg(-0.32f, 3.78f, 1.13f, 0.30f, -1.03f, 5.10f, 2.23f, 0.21f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(-1.87f, 6.70f, 1.16f, 2.12f, 1.82f, 2.09f, 0xA86935L),
            TreeCanopyPuff(0.47f, 5.49f, 3.05f, 2.23f, 1.63f, 2.04f, 0xA26533L),
            TreeCanopyPuff(2.91f, 4.16f, 4.32f, 2.13f, 2.17f, 2.01f, 0x9C6234L),
            TreeCanopyPuff(-1.44f, 3.65f, 2.06f, 2.20f, 1.72f, 1.98f, 0x995F33L),
            TreeCanopyPuff(-2.24f, 6.44f, 3.65f, 2.16f, 1.56f, 2.06f, 0xA66733L),
            TreeCanopyPuff(2.33f, 4.20f, 0.97f, 1.94f, 1.42f, 2.36f, 0x9B6031L),
            TreeCanopyPuff(3.35f, 6.33f, 1.84f, 2.30f, 1.63f, 2.14f, 0xA66834L),
            TreeCanopyPuff(2.53f, 8.99f, 2.14f, 2.09f, 1.62f, 2.32f, 0xB37038L),
            TreeCanopyPuff(0.03f, 7.99f, 3.04f, 2.09f, 1.57f, 2.20f, 0xAE6C37L),
            TreeCanopyPuff(0.44f, 9.84f, 0.13f, 2.03f, 1.81f, 2.02f, 0xB67138L),
            TreeCanopyPuff(-0.50f, 4.45f, -3.25f, 2.24f, 1.85f, 2.42f, 0x9D6232L),
            TreeCanopyPuff(2.34f, 5.78f, -3.49f, 2.19f, 1.39f, 2.45f, 0xA56734L),
            TreeCanopyPuff(-0.63f, 8.02f, -3.36f, 2.07f, 2.01f, 2.02f, 0xAF6D37L),
            TreeCanopyPuff(2.22f, 7.13f, -0.45f, 2.27f, 1.54f, 2.11f, 0xAA6936L),
            TreeCanopyPuff(2.04f, 9.16f, -1.24f, 2.02f, 1.66f, 2.06f, 0xB36F37L),
            TreeCanopyPuff(-1.78f, 9.65f, 1.06f, 2.07f, 1.49f, 2.20f, 0xB67239L),
        )
    )
    private val MOSSY_GIANT = Trees9Model(
        species = Trees9Species.MOSSY_GIANT,
        height = 14.80f,
        canopyRadius = 7.20f,
        barkHex = 0x5E5143L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.73f, 0.01f, 0.73f, -0.02f, 0.55f),
            TreeBranchSeg(0.01f, 0.73f, -0.02f, 0.47f, -0.02f, 2.38f, -0.02f, 0.34f),
            TreeBranchSeg(-0.02f, 2.38f, -0.02f, 0.43f, 0.01f, 3.69f, -0.05f, 0.31f),
            TreeBranchSeg(-0.02f, 2.38f, -0.02f, 0.43f, -0.06f, 4.70f, 0.04f, 0.30f),
            TreeBranchSeg(-0.06f, 4.70f, 0.04f, 0.38f, -0.02f, 5.58f, 0.04f, 0.28f),
            TreeBranchSeg(-0.06f, 4.70f, 0.04f, 0.38f, -0.13f, 6.41f, 0.19f, 0.26f),
            TreeBranchSeg(-0.06f, 4.70f, 0.04f, 0.38f, 0.12f, 6.52f, -0.23f, 0.26f),
            TreeBranchSeg(-0.13f, 6.41f, 0.19f, 0.34f, -4.34f, 8.06f, 1.90f, 0.23f),
            TreeBranchSeg(0.12f, 6.52f, -0.23f, 0.33f, 3.46f, 8.42f, -1.02f, 0.23f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(-3.02f, 12.34f, -1.81f, 2.05f, 1.53f, 1.99f, 0x7C9F5CL),
            TreeCanopyPuff(-4.20f, 10.72f, -3.02f, 1.88f, 1.74f, 2.28f, 0x769858L),
            TreeCanopyPuff(1.15f, 9.43f, 5.19f, 2.34f, 1.48f, 1.70f, 0x719154L),
            TreeCanopyPuff(-1.52f, 13.56f, 0.42f, 1.81f, 1.38f, 2.19f, 0x81A660L),
            TreeCanopyPuff(-1.12f, 12.32f, -3.06f, 2.09f, 1.53f, 1.97f, 0x7CA05CL),
            TreeCanopyPuff(3.13f, 9.56f, -3.23f, 2.36f, 1.83f, 2.71f, 0x719254L),
            TreeCanopyPuff(-2.68f, 12.22f, 3.07f, 2.11f, 1.77f, 2.02f, 0x7B9F5BL),
            TreeCanopyPuff(-4.52f, 9.17f, 2.47f, 2.24f, 1.92f, 2.67f, 0x709054L),
            TreeCanopyPuff(-0.58f, 12.41f, 2.99f, 2.03f, 1.55f, 2.03f, 0x7C9F5CL),
            TreeCanopyPuff(3.94f, 10.08f, 3.61f, 1.90f, 1.90f, 2.21f, 0x739456L),
            TreeCanopyPuff(1.06f, 11.43f, 4.45f, 2.12f, 1.45f, 1.87f, 0x789B59L),
            TreeCanopyPuff(-1.45f, 10.00f, -5.57f, 2.51f, 1.79f, 2.15f, 0x739455L),
            TreeCanopyPuff(3.48f, 11.93f, 0.17f, 1.98f, 1.66f, 2.25f, 0x7A9D5BL),
            TreeCanopyPuff(1.78f, 12.91f, 1.30f, 2.11f, 1.37f, 2.06f, 0x7EA25EL),
            TreeCanopyPuff(-3.34f, 12.65f, 0.78f, 1.86f, 1.79f, 1.88f, 0x7DA15DL),
            TreeCanopyPuff(1.53f, 13.32f, -1.64f, 1.90f, 1.53f, 2.15f, 0x80A45FL),
            TreeCanopyPuff(3.45f, 12.53f, -2.71f, 2.25f, 1.57f, 2.12f, 0x7DA05DL),
            TreeCanopyPuff(-0.09f, 13.57f, -0.56f, 1.84f, 1.43f, 2.03f, 0x80A55EL),
        )
    )
    private val SPRUCE = Trees9Model(
        species = Trees9Species.SPRUCE,
        height = 11.40f,
        canopyRadius = 2.97f,
        barkHex = 0x676833L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.57f, 0.00f, 0.23f, -0.00f, 0.44f),
            TreeBranchSeg(0.00f, 0.23f, -0.00f, 0.37f, -0.01f, 1.82f, -0.02f, 0.26f),
            TreeBranchSeg(-0.01f, 1.82f, -0.02f, 0.33f, 0.11f, 2.90f, 0.10f, 0.24f),
            TreeBranchSeg(-0.01f, 1.82f, -0.02f, 0.33f, -0.24f, 3.00f, -0.15f, 0.24f),
            TreeBranchSeg(0.11f, 2.90f, 0.10f, 0.31f, 0.34f, 4.01f, 0.09f, 0.22f),
            TreeBranchSeg(-0.24f, 3.00f, -0.15f, 0.31f, -0.19f, 4.10f, 0.42f, 0.22f),
            TreeBranchSeg(-0.24f, 3.00f, -0.15f, 0.31f, -0.05f, 3.89f, -0.06f, 0.22f),
            TreeBranchSeg(0.34f, 4.01f, 0.09f, 0.28f, 0.07f, 5.03f, -0.32f, 0.20f),
            TreeBranchSeg(0.34f, 4.01f, 0.09f, 0.28f, 0.32f, 5.06f, 0.35f, 0.20f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(-1.67f, 5.30f, -0.19f, 1.61f, 1.48f, 1.73f, 0x687B4BL),
            TreeCanopyPuff(0.01f, 3.44f, -1.66f, 2.00f, 1.46f, 1.72f, 0x5A6844L),
            TreeCanopyPuff(-0.11f, 10.65f, 0.60f, 1.20f, 0.91f, 1.13f, 0x8CB55EL),
            TreeCanopyPuff(-0.27f, 9.09f, -0.85f, 1.34f, 1.14f, 1.23f, 0x7F9B52L),
            TreeCanopyPuff(0.52f, 5.90f, -1.52f, 1.59f, 1.26f, 1.64f, 0x6D824DL),
            TreeCanopyPuff(-0.32f, 10.78f, -0.28f, 1.17f, 0.96f, 1.20f, 0x82B671L),
            TreeCanopyPuff(1.83f, 4.00f, 0.26f, 1.64f, 1.56f, 1.97f, 0x5C6B44L),
            TreeCanopyPuff(-1.07f, 7.75f, 0.08f, 1.44f, 1.29f, 1.59f, 0x789152L),
            TreeCanopyPuff(0.84f, 7.83f, -0.68f, 1.44f, 1.15f, 1.47f, 0x7A9254L),
            TreeCanopyPuff(0.46f, 10.50f, -0.03f, 1.13f, 0.94f, 1.20f, 0x8BAE54L),
            TreeCanopyPuff(-0.82f, 10.09f, 0.15f, 1.15f, 1.03f, 1.13f, 0x85A554L),
            TreeCanopyPuff(0.85f, 8.56f, 0.48f, 1.45f, 1.06f, 1.23f, 0x7C9751L),
            TreeCanopyPuff(0.34f, 5.90f, 1.68f, 1.85f, 1.46f, 1.52f, 0x6D814DL),
            TreeCanopyPuff(-0.98f, 3.26f, 1.46f, 1.87f, 1.51f, 1.85f, 0x596743L),
            TreeCanopyPuff(0.28f, 9.56f, 0.76f, 1.20f, 0.96f, 1.29f, 0x809C51L),
        )
    )
    private val POPLAR = Trees9Model(
        species = Trees9Species.POPLAR,
        height = 13.80f,
        canopyRadius = 2.33f,
        barkHex = 0x6E4C3AL,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.69f, 0.00f, 0.34f, 0.00f, 0.53f),
            TreeBranchSeg(0.00f, 0.34f, 0.00f, 0.45f, 0.82f, 2.54f, 0.37f, 0.31f),
            TreeBranchSeg(0.82f, 2.54f, 0.37f, 0.40f, -0.01f, 3.10f, 0.15f, 0.30f),
            TreeBranchSeg(0.82f, 2.54f, 0.37f, 0.40f, 0.22f, 3.90f, -0.30f, 0.28f),
            TreeBranchSeg(0.22f, 3.90f, -0.30f, 0.36f, 0.36f, 4.06f, -0.72f, 0.28f),
            TreeBranchSeg(0.22f, 3.90f, -0.30f, 0.36f, 0.73f, 4.17f, 0.36f, 0.28f),
            TreeBranchSeg(0.22f, 3.90f, -0.30f, 0.36f, -0.17f, 4.83f, 0.18f, 0.27f),
            TreeBranchSeg(-0.17f, 4.83f, 0.18f, 0.34f, 0.28f, 6.04f, 1.35f, 0.24f),
            TreeBranchSeg(-0.17f, 4.83f, 0.18f, 0.34f, -0.88f, 5.89f, -0.03f, 0.25f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(0.99f, 9.37f, 0.87f, 1.19f, 0.94f, 1.12f, 0x77A341L),
            TreeCanopyPuff(0.45f, 9.48f, -0.99f, 1.11f, 1.03f, 1.09f, 0x7AA644L),
            TreeCanopyPuff(-0.15f, 10.60f, 1.15f, 1.08f, 1.03f, 1.03f, 0x7CA944L),
            TreeCanopyPuff(0.27f, 5.92f, 1.52f, 1.27f, 1.33f, 1.27f, 0x71963DL),
            TreeCanopyPuff(-0.63f, 11.87f, -0.18f, 1.05f, 0.83f, 1.11f, 0x80AE47L),
            TreeCanopyPuff(0.19f, 6.97f, -1.32f, 1.37f, 1.17f, 1.09f, 0x749D40L),
            TreeCanopyPuff(-0.99f, 9.71f, 0.58f, 1.09f, 0.82f, 1.18f, 0x79A442L),
            TreeCanopyPuff(0.56f, 12.38f, 0.14f, 1.00f, 0.78f, 1.27f, 0x7FAE45L),
            TreeCanopyPuff(-1.18f, 5.88f, -0.39f, 1.33f, 1.43f, 1.20f, 0x74933CL),
            TreeCanopyPuff(-0.94f, 7.47f, 1.04f, 1.11f, 1.01f, 1.14f, 0x759F41L),
            TreeCanopyPuff(1.29f, 6.94f, 0.20f, 1.15f, 1.07f, 1.30f, 0x749D40L),
            TreeCanopyPuff(-0.76f, 10.24f, -0.62f, 1.09f, 0.91f, 1.00f, 0x76A33FL),
            TreeCanopyPuff(0.98f, 10.78f, -0.08f, 1.04f, 0.87f, 1.20f, 0x7BA944L),
            TreeCanopyPuff(0.00f, 13.15f, -0.13f, 1.08f, 0.77f, 1.13f, 0x83B247L),
        )
    )
    private val REDWOOD = Trees9Model(
        species = Trees9Species.REDWOOD,
        height = 16.00f,
        canopyRadius = 3.06f,
        barkHex = 0x754A32L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.79f, 0.02f, 0.89f, 0.00f, 0.60f),
            TreeBranchSeg(0.02f, 0.89f, 0.00f, 0.51f, -0.02f, 2.31f, -0.00f, 0.37f),
            TreeBranchSeg(-0.02f, 2.31f, -0.00f, 0.47f, 0.06f, 4.31f, -0.12f, 0.33f),
            TreeBranchSeg(-0.02f, 2.31f, -0.00f, 0.47f, -0.02f, 3.51f, 0.01f, 0.35f),
            TreeBranchSeg(0.06f, 4.31f, -0.12f, 0.43f, 0.15f, 4.89f, -0.33f, 0.32f),
            TreeBranchSeg(0.06f, 4.31f, -0.12f, 0.43f, 0.56f, 4.94f, -1.20f, 0.32f),
            TreeBranchSeg(0.06f, 4.31f, -0.12f, 0.43f, 0.33f, 5.50f, 0.45f, 0.31f),
            TreeBranchSeg(0.33f, 5.50f, 0.45f, 0.40f, 0.07f, 6.30f, 0.55f, 0.30f),
            TreeBranchSeg(0.33f, 5.50f, 0.45f, 0.40f, 0.14f, 7.34f, 0.25f, 0.28f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(0.37f, 5.55f, -0.01f, 1.19f, 1.27f, 1.54f, 0x5C7640L),
            TreeCanopyPuff(2.01f, 9.14f, 0.18f, 1.27f, 1.23f, 1.21f, 0x5D6D4BL),
            TreeCanopyPuff(-1.37f, 10.28f, 0.94f, 1.37f, 1.16f, 1.33f, 0x61724EL),
            TreeCanopyPuff(-2.08f, 9.34f, -1.00f, 1.13f, 0.95f, 1.29f, 0x5F704CL),
            TreeCanopyPuff(-1.20f, 8.65f, 0.32f, 1.44f, 0.92f, 1.26f, 0x5D6D4AL),
            TreeCanopyPuff(-0.75f, 9.50f, -1.62f, 1.26f, 0.96f, 1.26f, 0x5E6E4BL),
            TreeCanopyPuff(-0.43f, 14.59f, -0.51f, 1.23f, 0.92f, 1.37f, 0x6C8156L),
            TreeCanopyPuff(0.61f, 11.46f, -1.06f, 1.35f, 1.15f, 1.28f, 0x657751L),
            TreeCanopyPuff(-0.33f, 8.51f, 1.49f, 1.25f, 1.10f, 1.47f, 0x5D704AL),
            TreeCanopyPuff(-0.98f, 11.24f, -1.18f, 1.29f, 1.09f, 1.32f, 0x62734FL),
            TreeCanopyPuff(0.63f, 9.65f, -2.10f, 1.22f, 1.00f, 1.21f, 0x5E6E4BL),
            TreeCanopyPuff(1.11f, 11.26f, 0.37f, 1.33f, 1.24f, 1.29f, 0x63734FL),
            TreeCanopyPuff(-0.26f, 12.79f, 0.32f, 1.55f, 1.06f, 1.54f, 0x667752L),
            TreeCanopyPuff(0.57f, 10.44f, 1.65f, 1.36f, 1.03f, 1.27f, 0x60714DL),
            TreeCanopyPuff(0.61f, 15.06f, -0.79f, 1.18f, 0.89f, 1.22f, 0x6D8358L),
        )
    )
    private val SONNERAT = Trees9Model(
        species = Trees9Species.SONNERAT,
        height = 10.20f,
        canopyRadius = 5.27f,
        barkHex = 0x5F5141L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.50f, 0.00f, 0.51f, -0.00f, 0.38f),
            TreeBranchSeg(0.00f, 0.51f, -0.00f, 0.33f, -0.01f, 1.20f, 0.02f, 0.24f),
            TreeBranchSeg(-0.01f, 1.20f, 0.02f, 0.31f, -0.03f, 2.26f, -0.01f, 0.22f),
            TreeBranchSeg(-0.01f, 1.20f, 0.02f, 0.31f, -0.04f, 2.76f, -0.00f, 0.21f),
            TreeBranchSeg(-0.04f, 2.76f, -0.00f, 0.27f, -0.41f, 3.57f, 0.11f, 0.20f),
            TreeBranchSeg(-0.04f, 2.76f, -0.00f, 0.27f, -2.81f, 3.72f, 2.22f, 0.19f),
            TreeBranchSeg(-0.04f, 2.76f, -0.00f, 0.27f, -2.85f, 3.79f, 0.19f, 0.19f),
            TreeBranchSeg(-0.41f, 3.57f, 0.11f, 0.25f, 0.74f, 4.51f, -1.20f, 0.18f),
            TreeBranchSeg(-2.81f, 3.72f, 2.22f, 0.25f, -1.61f, 4.81f, 1.65f, 0.17f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(-2.65f, 5.12f, -1.50f, 1.87f, 1.37f, 1.93f, 0x646243L),
            TreeCanopyPuff(-3.45f, 5.05f, 0.47f, 1.93f, 1.53f, 1.95f, 0x646243L),
            TreeCanopyPuff(-2.59f, 4.94f, 2.55f, 2.06f, 1.62f, 1.93f, 0x646243L),
            TreeCanopyPuff(3.86f, 5.55f, -0.77f, 2.31f, 1.53f, 2.01f, 0x676445L),
            TreeCanopyPuff(-0.77f, 5.06f, -2.61f, 2.17f, 1.48f, 1.79f, 0x646243L),
            TreeCanopyPuff(-1.69f, 6.78f, -1.13f, 1.72f, 1.44f, 1.78f, 0x6C6948L),
            TreeCanopyPuff(0.03f, 7.81f, -1.07f, 1.86f, 1.52f, 1.81f, 0x706D4BL),
            TreeCanopyPuff(0.23f, 5.29f, 2.96f, 2.24f, 1.27f, 2.00f, 0x656344L),
            TreeCanopyPuff(-0.92f, 8.22f, 1.14f, 1.84f, 1.61f, 1.95f, 0x716F4CL),
            TreeCanopyPuff(1.46f, 8.83f, 0.74f, 1.91f, 1.38f, 1.87f, 0x74714EL),
            TreeCanopyPuff(-2.54f, 7.65f, -0.18f, 1.89f, 1.34f, 1.81f, 0x6F6D4AL),
            TreeCanopyPuff(-3.12f, 8.58f, 0.43f, 1.83f, 1.36f, 1.81f, 0x73704DL),
            TreeCanopyPuff(-1.66f, 9.38f, 2.02f, 1.79f, 1.41f, 2.05f, 0x76734FL),
            TreeCanopyPuff(3.09f, 5.67f, 1.78f, 2.10f, 1.37f, 2.09f, 0x666444L),
            TreeCanopyPuff(0.91f, 7.02f, 1.36f, 1.95f, 1.38f, 2.00f, 0x6D6A49L),
        )
    )
    private val JUNGLE_CANOPY = Trees9Model(
        species = Trees9Species.JUNGLE_CANOPY,
        height = 14.40f,
        canopyRadius = 3.14f,
        barkHex = 0x6F4D37L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.71f, -0.00f, 0.79f, 0.00f, 0.54f),
            TreeBranchSeg(-0.00f, 0.79f, 0.00f, 0.46f, 0.01f, 2.10f, -0.01f, 0.33f),
            TreeBranchSeg(0.01f, 2.10f, -0.01f, 0.43f, -0.12f, 4.07f, -0.30f, 0.30f),
            TreeBranchSeg(0.01f, 2.10f, -0.01f, 0.43f, 0.63f, 4.03f, -0.29f, 0.30f),
            TreeBranchSeg(0.63f, 4.03f, -0.29f, 0.38f, 0.74f, 4.28f, -0.52f, 0.29f),
            TreeBranchSeg(0.63f, 4.03f, -0.29f, 0.38f, 0.48f, 4.28f, -0.50f, 0.29f),
            TreeBranchSeg(-0.12f, 4.07f, -0.30f, 0.38f, -0.38f, 4.47f, -0.52f, 0.29f),
            TreeBranchSeg(-0.38f, 4.47f, -0.52f, 0.37f, -0.05f, 5.84f, -0.05f, 0.26f),
            TreeBranchSeg(-0.38f, 4.47f, -0.52f, 0.37f, -0.35f, 5.68f, -0.42f, 0.27f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(-0.17f, 5.11f, -0.31f, 1.33f, 1.53f, 1.13f, 0x667C4FL),
            TreeCanopyPuff(-0.33f, 9.61f, -1.19f, 1.01f, 0.85f, 1.12f, 0x69864EL),
            TreeCanopyPuff(-0.77f, 11.31f, 1.09f, 1.11f, 0.85f, 1.20f, 0x6C8C51L),
            TreeCanopyPuff(0.10f, 12.05f, -1.05f, 1.30f, 0.89f, 1.19f, 0x6D8D50L),
            TreeCanopyPuff(-1.65f, 10.23f, 1.52f, 1.11f, 0.78f, 1.25f, 0x67884DL),
            TreeCanopyPuff(-2.24f, 11.21f, -1.06f, 0.95f, 0.73f, 1.18f, 0x678A4CL),
            TreeCanopyPuff(0.21f, 12.45f, 0.38f, 1.17f, 0.88f, 1.16f, 0x6F8F52L),
            TreeCanopyPuff(0.88f, 11.29f, 0.57f, 1.09f, 0.89f, 1.09f, 0x6C8B50L),
            TreeCanopyPuff(-0.45f, 13.09f, -0.34f, 1.09f, 0.87f, 1.14f, 0x6D9151L),
            TreeCanopyPuff(-1.07f, 10.25f, 0.22f, 1.06f, 0.79f, 1.00f, 0x6A874EL),
            TreeCanopyPuff(-1.64f, 10.62f, -0.56f, 1.04f, 0.87f, 0.97f, 0x6A884EL),
            TreeCanopyPuff(1.09f, 9.57f, 0.47f, 1.16f, 0.96f, 1.10f, 0x69854EL),
            TreeCanopyPuff(0.25f, 11.39f, 2.40f, 1.05f, 0.83f, 1.04f, 0x6A8C4FL),
            TreeCanopyPuff(0.64f, 10.65f, 1.63f, 1.04f, 0.91f, 1.04f, 0x68894DL),
            TreeCanopyPuff(0.79f, 10.11f, -1.26f, 1.21f, 0.74f, 1.05f, 0x67874CL),
            TreeCanopyPuff(0.74f, 13.33f, -0.62f, 1.17f, 0.86f, 1.11f, 0x6D9150L),
        )
    )
    private val OAK_SHRUB = Trees9Model(
        species = Trees9Species.OAK_SHRUB,
        height = 7.60f,
        canopyRadius = 2.26f,
        barkHex = 0x525841L,
        branches = arrayOf(
            TreeBranchSeg(0.00f, -0.45f, 0.00f, 0.38f, -0.28f, 0.30f, 0.05f, 0.29f),
            TreeBranchSeg(-0.28f, 0.30f, 0.05f, 0.24f, 0.14f, 1.11f, 0.06f, 0.18f),
            TreeBranchSeg(0.14f, 1.11f, 0.06f, 0.23f, -0.28f, 1.78f, -0.02f, 0.16f),
            TreeBranchSeg(0.14f, 1.11f, 0.06f, 0.23f, -0.29f, 2.04f, -0.25f, 0.16f),
            TreeBranchSeg(-0.29f, 2.04f, -0.25f, 0.20f, -0.32f, 2.35f, -0.64f, 0.15f),
            TreeBranchSeg(-0.29f, 2.04f, -0.25f, 0.20f, -0.95f, 2.45f, 0.23f, 0.15f),
            TreeBranchSeg(-0.29f, 2.04f, -0.25f, 0.20f, -0.36f, 2.52f, 0.07f, 0.15f),
            TreeBranchSeg(-0.36f, 2.52f, 0.07f, 0.19f, 0.05f, 3.08f, 0.62f, 0.14f),
            TreeBranchSeg(-0.36f, 2.52f, 0.07f, 0.19f, 0.56f, 3.18f, 0.88f, 0.14f),
        ),
        puffs = arrayOf(
            TreeCanopyPuff(0.33f, 4.73f, -1.17f, 0.81f, 0.68f, 0.86f, 0x7A995EL),
            TreeCanopyPuff(1.00f, 4.05f, -0.57f, 0.93f, 0.72f, 0.93f, 0x779161L),
            TreeCanopyPuff(-1.07f, 5.55f, -0.92f, 0.93f, 0.77f, 0.87f, 0x83AA64L),
            TreeCanopyPuff(-0.89f, 3.42f, -1.06f, 1.10f, 1.03f, 0.81f, 0x657E57L),
            TreeCanopyPuff(0.71f, 3.10f, 1.29f, 1.09f, 0.75f, 1.01f, 0x61784FL),
            TreeCanopyPuff(0.28f, 5.34f, 0.89f, 1.05f, 0.75f, 0.82f, 0x79A25CL),
            TreeCanopyPuff(0.92f, 1.58f, 0.00f, 0.80f, 0.67f, 0.97f, 0x59684DL),
            TreeCanopyPuff(-0.83f, 6.56f, -0.32f, 0.87f, 0.63f, 0.89f, 0x90B666L),
            TreeCanopyPuff(0.06f, 6.23f, -0.23f, 0.91f, 0.67f, 0.89f, 0x85B363L),
            TreeCanopyPuff(-1.63f, 2.19f, 0.40f, 0.87f, 0.63f, 1.02f, 0x5D744DL),
            TreeCanopyPuff(-1.18f, 5.60f, 0.88f, 0.99f, 0.83f, 0.99f, 0x7AA65EL),
            TreeCanopyPuff(-0.27f, 6.67f, 0.27f, 0.78f, 0.75f, 0.76f, 0x8DBE66L),
        )
    )

    fun get(species: Trees9Species): Trees9Model = when (species) {
        Trees9Species.WALNUT -> WALNUT
        Trees9Species.MOSSY_GIANT -> MOSSY_GIANT
        Trees9Species.SPRUCE -> SPRUCE
        Trees9Species.POPLAR -> POPLAR
        Trees9Species.REDWOOD -> REDWOOD
        Trees9Species.SONNERAT -> SONNERAT
        Trees9Species.JUNGLE_CANOPY -> JUNGLE_CANOPY
        Trees9Species.OAK_SHRUB -> OAK_SHRUB
    }
}
