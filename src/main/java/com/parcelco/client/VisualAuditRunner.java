package com.parcelco.client;

import com.parcelco.ParcelCoMod;
import com.parcelco.client.screen.ParcelStationScreen;
import com.parcelco.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.File;

/**
 * Automated visual audit runner active ONLY when -Dparcelco.visualAudit=true.
 * Tours the ParcelDemo flatworld, captures screenshots of the structures,
 * blocks, entities, and screens, and exits Minecraft cleanly.
 */
public final class VisualAuditRunner {
    private static int phase = 0;
    private static int waitTicks = 80;
    private static int groundY = -60;

    private VisualAuditRunner() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.connection == null) {
            return;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        File gameDir = mc.gameDirectory;
        File auditDir = new File(gameDir, "screenshots/audit");
        auditDir.mkdirs();

        switch (phase) {
            case 0 -> {
                groundY = mc.player.blockPosition().getY();
                mc.options.hideGui = true;
                tp(mc, 14.0, groundY + 9.0, 12.0, 138.0f, 24.0f);
                waitTicks = 30;
                phase++;
            }
            case 1 -> {
                grab(mc, auditDir, "01_overview.png");
                tp(mc, -4.5, groundY + 2.2, 3.2, 138.0f, 12.0f);
                waitTicks = 25;
                phase++;
            }
            case 2 -> {
                grab(mc, auditDir, "02_asian_shelter_closeup.png");
                tp(mc, 4.5, groundY + 3.2, 9.5, 175.0f, 10.0f);
                waitTicks = 25;
                phase++;
            }
            case 3 -> {
                grab(mc, auditDir, "03_post_office_exterior.png");
                tp(mc, 4.5, groundY + 2.2, -3.2, -162.0f, 14.0f);
                waitTicks = 25;
                phase++;
            }
            case 4 -> {
                grab(mc, auditDir, "04_post_office_interior.png");
                tp(mc, 3.5, groundY + 2.2, -7.2, 125.0f, 24.0f);
                waitTicks = 25;
                phase++;
            }
            case 5 -> {
                grab(mc, auditDir, "05_pallets_and_parcels.png");
                tp(mc, -0.5, groundY + 1.8, 6.2, 176.0f, 18.0f);
                waitTicks = 25;
                phase++;
            }
            case 6 -> {
                grab(mc, auditDir, "06_parcel_carts.png");
                mc.options.hideGui = false;
                tp(mc, 5.0, groundY, -5.0, 180.0f, 15.0f);
                mc.player.connection.sendCommand("parcel audit_open station");
                waitTicks = 25;
                phase++;
            }
            case 7 -> {
                grab(mc, auditDir, "07_gui_station_catalog.png");
                if (mc.screen instanceof ParcelStationScreen s) s.selectTabForAudit(1);
                waitTicks = 12;
                phase++;
            }
            case 8 -> {
                grab(mc, auditDir, "08_gui_station_sell.png");
                if (mc.screen instanceof ParcelStationScreen s) s.selectTabForAudit(2);
                waitTicks = 12;
                phase++;
            }
            case 9 -> {
                grab(mc, auditDir, "09_gui_station_inbox.png");
                if (mc.screen instanceof ParcelStationScreen s) s.selectTabForAudit(3);
                waitTicks = 12;
                phase++;
            }
            case 10 -> {
                grab(mc, auditDir, "10_gui_station_network.png");
                mc.setScreen(null);
                tp(mc, 9.0, groundY, -9.0, -90.0f, 15.0f);
                mc.player.connection.sendCommand("parcel audit_open label_desk");
                waitTicks = 20;
                phase++;
            }
            case 11 -> {
                grab(mc, auditDir, "11_gui_label_desk.png");
                mc.setScreen(null);
                tp(mc, -1.5, groundY, 3.0, 90.0f, 15.0f);
                mc.player.connection.sendCommand("parcel audit_open cart");
                waitTicks = 20;
                phase++;
            }
            case 12 -> {
                grab(mc, auditDir, "12_gui_parcel_cart.png");
                mc.setScreen(null);
                mc.player.connection.sendCommand("parcel audit_open app");
                waitTicks = 20;
                phase++;
            }
            case 13 -> {
                grab(mc, auditDir, "13_gui_parazon_app.png");
                waitTicks = 15;
                phase++;
            }
            case 14 -> {
                ModItems.PARCEL_GUIDE.get().use(mc.level, mc.player, InteractionHand.MAIN_HAND);
                waitTicks = 10;
                phase++;
            }
            case 15 -> {
                grab(mc, auditDir, "14_guide_start.png");
                if (mc.screen instanceof BookViewScreen book) book.setPage(4);
                waitTicks = 10;
                phase++;
            }
            case 16 -> {
                grab(mc, auditDir, "15_guide_storage.png");
                waitTicks = 10;
                phase++;
            }
            case 17 -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                tp(mc, 7.0, groundY + 0.45, -8.8, -93.0f, 24.0f);
                waitTicks = 20;
                phase++;
            }
            case 18 -> {
                grab(mc, auditDir, "16_workshop_tools.png");
                tp(mc, 7.5, groundY + 0.4, -3.8, 177.0f, 16.0f);
                waitTicks = 20;
                phase++;
            }
            case 19 -> {
                grab(mc, auditDir, "17_workstation.png");
                waitTicks = 10;
                phase++;
            }
            case 20 -> {
                mc.options.hideGui = false;
                if (net.neoforged.fml.ModList.get().isLoaded("jade")) {
                    tp(mc, 1.35, groundY + 0.4, -7.0, 122.0f, 57.0f);
                    waitTicks = 22;
                    phase++;
                } else {
                    phase = 22;
                }
            }
            case 21 -> {
                grab(mc, auditDir, "18_jade_parcel_details.png");
                phase++;
            }
            case 22 -> {
                mc.options.hideGui = true;
                tp(mc, 7.6, groundY + 0.1, -8.97, -91.5f, 20.0f);
                waitTicks = 22;
                phase++;
            }
            case 23 -> {
                grab(mc, auditDir, "19_postal_workstations.png");
                phase++;
            }
            case 24 -> {
                mc.options.hideGui = false;
                ParcelCoMod.LOGGER.info("Visual audit complete! Stopping client.");
                mc.stop();
                phase++;
            }
        }
    }

    private static void tp(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        String cmd = String.format(java.util.Locale.ROOT, "parcel audit_tp %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch);
        mc.player.connection.sendCommand(cmd);
    }

    private static void grab(Minecraft mc, File dir, String filename) {
        Screenshot.grab(dir, filename, mc.getMainRenderTarget(), msg ->
                ParcelCoMod.LOGGER.info("Audit screenshot saved: {}", filename));
    }
}
