package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.ShowroomCarId

/**
 * Generated meshes for a complete showroom vehicle, split so wheels spin and front wheels steer
 * independently while brake calipers stay fixed to the hubs.
 */
data class GeneratedCarMeshes(
    val body: MeshData,
    val wheelSpin: MeshData,
    val caliper: MeshData,
    val contactShadow: MeshData
)

/**
 * Clean orchestrator dispatching to bespoke photo-referenced supercar builders:
 *  - [FordGt2017Builder] (2017 Ford GT with hollow flying buttresses, hood ducts, twin stripes)
 *  - [AventadorSvjBuilder] (Lamborghini Aventador SVJ with wedge body, V12 louvers, ALA 2.0 wing)
 *  - [CarExteriorBuilder] + [CarInteriorBuilder] (clean dark-glass silhouettes for remaining cars)
 *  - [CarWheelBuilder] (36-segment slick tires, 3 rim styles, floating discs, 6-piston calipers)
 */
object CarMeshGenerator {

    fun generate(config: CarBuildConfig): GeneratedCarMeshes {
        val mb = MeshBuilder()

        when (config.carId) {
            ShowroomCarId.FORD_GT_2017 -> FordGt2017Builder.build(mb, config)
            ShowroomCarId.AVENTADOR_SVJ -> AventadorSvjBuilder.build(mb, config)
            ShowroomCarId.FERATTI_488_GTX -> Feratti488Builder.build(mb, config)
            ShowroomCarId.PORSCHA_911_RS -> Porscha911Builder.build(mb, config)
            ShowroomCarId.JAGUARD_FTYPE_R -> JaguardFTypeBuilder.build(mb, config)
            ShowroomCarId.FERATTI_250_GTR -> Feratti250GtoBuilder.build(mb, config)
            ShowroomCarId.MERCEDEZ_300_SLX -> Mercedez300SlBuilder.build(mb, config)
            ShowroomCarId.BMV_507_ROADSTER -> Bmv507Builder.build(mb, config)
            ShowroomCarId.KORSEN_V10_LM -> KorsenV10Builder.build(mb, config)
            else -> {
                val paintColor = config.paintColor()
                val paintMat = VertexMaterial(
                    metallic = config.paint.metallic,
                    roughness = config.paint.roughness,
                    emissive = 0f,
                    clearCoat = config.paint.clearCoat
                )
                CarExteriorBuilder.build(mb, config)
                CarInteriorBuilder.build(
                    mb = mb,
                    car = config.carId,
                    paintColor = paintColor,
                    paintMat = paintMat,
                    carbon = Color4.fromHex(0x161A21),
                    darkTrim = Color4.fromHex(0x0B0E14)
                )
            }
        }

        CarCustomAeroBuilder.applyCustomExtras(mb, config)

        val body = mb.build()
        val wheelSpin = CarWheelBuilder.buildWheel(config)
        val caliper = CarWheelBuilder.buildCaliper(config)
        val contactShadow = CarWheelBuilder.buildContactShadow(config.carId)

        return GeneratedCarMeshes(body, wheelSpin, caliper, contactShadow)
    }
}
