package com.caraca.customs.network

import com.caraca.customs.client.compat.CatchIndicatorOthers
import com.caraca.customs.client.gui.caracatron.CaracatronScreen
import com.caraca.customs.client.radar.RadarClient
import com.caraca.customs.client.spawnalert.SpawnBeamClient
import com.caraca.customs.client.gui.caracatron.notes.CaracatronNotesWorld
import com.caraca.customs.client.gui.caracatron.wiki.CaracatronWikiImages
import com.caraca.customs.client.gui.caracatron.wiki.CaracatronWikiWorld
import com.caraca.customs.client.gui.caracatron.wiki.edit.CaracatronWikiUploads
import com.caraca.customs.config.DynamicConfig
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking

/**
 * Client side of the mod's packets: config sync, the Caracatron's screen data and the Wiki's guides and pictures. The
 * client's own config file is loaded back on disconnect, so server values never leak into other worlds, and the world's
 * guides are forgotten.
 *
 * @author hadouz01
 * @since 1.0.0
 */
object ClientNetworkHandler {

    /**
     * Binds the configuration sync, Caracatron and Wiki receivers and the disconnect restore hook.
     */
    fun register() {
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncPayload.TYPE) { payload, context ->
            context.client().execute {
                DynamicConfig.loadFromJsonString(payload.configJson)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronOpenPayload.TYPE) { payload, context ->
            context.client().execute {
                CaracatronScreen.open(payload)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronSpawnInfoPayload.TYPE) { payload, context ->
            context.client().execute {
                (context.client().screen as? CaracatronScreen)?.receiveSpawnInfo(payload)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronMaterialInfoPayload.TYPE) { payload, context ->
            context.client().execute {
                (context.client().screen as? CaracatronScreen)?.receiveMaterialInfo(payload)
            }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronWikiSyncPayload.TYPE) { payload, context ->
            context.client().execute { CaracatronWikiWorld.reset(payload.removed) }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronWikiGuidePayload.TYPE) { payload, context ->
            context.client().execute { CaracatronWikiWorld.apply(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronWikiSaveResultPayload.TYPE) { payload, context ->
            context.client().execute { CaracatronWikiUploads.onSaveResult(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronWikiImageUploadedPayload.TYPE) { payload, context ->
            context.client().execute { CaracatronWikiUploads.onUploaded(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronWikiImagePayload.TYPE) { payload, context ->
            context.client().execute { CaracatronWikiImages.receive(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaracatronNotesSyncPayload.TYPE) { payload, context ->
            context.client().execute { CaracatronNotesWorld.apply(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(RadarSyncPayload.TYPE) { payload, context ->
            context.client().execute { RadarClient.update(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(SpawnBeamPayload.TYPE) { payload, context ->
            context.client().execute { SpawnBeamClient.update(payload) }
        }

        ClientPlayNetworking.registerGlobalReceiver(CaughtByOthersPayload.TYPE) { payload, context ->
            context.client().execute { CatchIndicatorOthers.update(payload.species) }
        }

        ClientPlayConnectionEvents.DISCONNECT.register { _, client ->
            client.execute {
                DynamicConfig.load()
                CatchIndicatorOthers.clear()
                RadarClient.clear()
                SpawnBeamClient.clear()
                CaracatronNotesWorld.clear()
                CaracatronWikiWorld.clear()
                CaracatronWikiImages.clear()
                CaracatronWikiUploads.clear()
            }
        }
    }
}
