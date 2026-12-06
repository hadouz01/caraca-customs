package com.caraca

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator

/**
 * Fabric data generation entrypoint.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object CaracaCustomsDataGenerator : DataGeneratorEntrypoint {

    /**
     * Does nothing for now, every data file is written by hand.
     *
     * @param fabricDataGenerator Fabric's data generator.
     */
    override fun onInitializeDataGenerator(fabricDataGenerator: FabricDataGenerator) {
    }
}