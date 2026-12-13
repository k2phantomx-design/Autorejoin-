package com.example.autorejoin;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;

public class AutoRejoinClient implements ClientModInitializer {

    // ---- Settings (20 ticks = 1 second) ----
    private static final int RETRY_DELAY_TICKS = 100;   // wait 5s between attempts
    private static final int COMMAND_DELAY_TICKS = 60;  // wait 3s after joining, then send command
    private static final String COMMAND = "server lifesteal"; // no leading slash

    private static ServerInfo lastServer;
    private static int reconnectTicks = -1;
    private static int commandTicks = -1;
    private static boolean commandSent = false;

    @Override
    public void onInitializeClient() {
        // Joined a server: remember it, schedule the command (once per connection)
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerInfo info = client.getCurrentServerEntry();
            if (info != null) {
                lastServer = info;
            }
            reconnectTicks = -1;
            if (!commandSent) {
                commandSent = true;
                commandTicks = COMMAND_DELAY_TICKS;
            }
        });

        // Lost connection: allow the command to be sent again on next join
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            commandSent = false;
            commandTicks = -1;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Send /server lifesteal after joining
            if (commandTicks > 0) {
                commandTicks--;
                if (commandTicks == 0 && client.getNetworkHandler() != null) {
                    client.getNetworkHandler().sendChatCommand(COMMAND);
                }
            }

            // Auto reconnect: only when the "Disconnected" screen is showing
            // (clicking Disconnect yourself does NOT trigger this)
            if (client.currentScreen instanceof DisconnectedScreen && lastServer != null) {
                if (reconnectTicks < 0) {
                    reconnectTicks = RETRY_DELAY_TICKS;
                } else if (--reconnectTicks == 0) {
                    reconnectTicks = -1;
                    ConnectScreen.connect(
                            new MultiplayerScreen(new TitleScreen()),
                            client,
                            ServerAddress.parse(lastServer.address),
                            lastServer,
                            false,
                            null
                    );
                }
            } else {
                reconnectTicks = -1;
            }
        });
    }
}
