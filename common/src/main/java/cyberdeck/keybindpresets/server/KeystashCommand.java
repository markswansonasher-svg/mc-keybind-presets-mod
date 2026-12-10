package cyberdeck.keybindpresets.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import cyberdeck.keybindpresets.Constants;
import cyberdeck.keybindpresets.preset.Preset;
import cyberdeck.keybindpresets.preset.PresetFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * /keystash offer [name] - offer the keys from your own game to players who join (operators only).
 * /keystash info         - what is offered right now.
 * /keystash clear        - stop offering a preset.
 * "offer" asks the operator's game for its keys; the game answers with them (see onKeys).
 */
public final class KeystashCommand {
    /** What each loader does on the network. */
    public interface Net {
        /** The player's game can answer "send me your keys" (Keystash 1.2 or newer). */
        boolean canSendKeys(ServerPlayer p);
        /** The player's game can take the server's preset (any Keystash version). */
        boolean canTakePreset(ServerPlayer p);
        void requestKeys(ServerPlayer p);
        void sendPreset(ServerPlayer p, byte[] payload);
    }

    /** The one preset this server offers (config/keypresets/server.json). */
    public static final ServerPreset PRESET = ServerPreset.standard();
    public static final int OPERATOR = 2;                       // the level /gamemode and /tp need
    private static final String DEFAULT_NAME = "Server keys";
    private static final long ANSWER_WITHIN_MS = 30_000;
    private static final Map<UUID, Pending> pending = new HashMap<>();

    private record Pending(String name, long until) {}

    private KeystashCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d, Net net) {
        d.register(Commands.literal("keystash")
                .requires(s -> s.hasPermission(OPERATOR))
                .then(Commands.literal("offer")
                        .executes(c -> offer(c.getSource(), DEFAULT_NAME, net))
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(c -> offer(c.getSource(), StringArgumentType.getString(c, "name"), net))))
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("clear").executes(c -> clear(c.getSource()))));
    }

    private static int offer(CommandSourceStack src, String name, Net net) {
        ServerPlayer player = src.getPlayer();
        if (player == null) {
            src.sendFailure(Component.literal("Run this in the game: it offers the keys from your own game."));
            return 0;
        }
        name = name.trim();
        if (name.isEmpty() || name.length() > 60) {
            src.sendFailure(Component.literal("Pick a name of 1 to 60 characters."));
            return 0;
        }
        if (!net.canSendKeys(player)) {
            src.sendFailure(Component.literal("Your game needs Keystash 1.2 or newer to send its keys."));
            return 0;
        }
        synchronized (pending) {
            pending.put(player.getUUID(), new Pending(name, System.currentTimeMillis() + ANSWER_WITHIN_MS));
        }
        net.requestKeys(player);
        src.sendSuccess(() -> Component.literal("Asking your game for its keys…").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    /** The operator's game answered with its keys (on the server thread). */
    public static void onKeys(ServerPlayer player, byte[] data, Net net) {
        Pending p;
        synchronized (pending) {
            p = pending.remove(player.getUUID());
        }
        if (p == null || System.currentTimeMillis() > p.until()) return;        // nobody asked (or too late): ignore
        if (!player.hasPermissions(OPERATOR)) return;                            // no longer an operator
        try {
            Preset saved = PRESET.save(ServerPreset.read(data).withName(p.name()));
            Constants.LOG.info("{} set the offered keybind preset to \"{}\" ({} keys)",
                    player.getGameProfile().getName(), saved.name(), saved.keys().size());
            byte[] b = PRESET.payload();
            int sent = 0;
            if (b != null) {
                for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
                    if (other != player && net.canTakePreset(other)) {
                        net.sendPreset(other, b);
                        sent++;
                    }
                }
            }
            String now = sent == 0 ? "" : " " + sent + (sent == 1 ? " player" : " players") + " online now will be asked too.";
            player.sendSystemMessage(Component.literal("Now offering \"" + saved.name() + "\" (" + saved.keys().size()
                    + " keys) to players who join with Keystash." + now).withStyle(ChatFormatting.GREEN));
        } catch (IOException | PresetFormat.BadPresetException e) {
            Constants.LOG.warn("Couldn't save the keybind preset from {}: {}", player.getGameProfile().getName(), e.getMessage());
            player.sendSystemMessage(Component.literal("Couldn't save your keys as the server's preset: " + e.getMessage())
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static int info(CommandSourceStack src) {
        Preset p = PRESET.preset();
        if (p == null) {
            src.sendSuccess(() -> Component.literal("No keybind preset is offered. Run /keystash offer in the game to offer your own keys."), false);
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Offering \"" + p.name() + "\" (" + p.keys().size() + " keys) to players who join with Keystash. File: "
                + PRESET.file()), false);
        return 1;
    }

    private static int clear(CommandSourceStack src) {
        try {
            boolean was = PRESET.clear();
            src.sendSuccess(() -> Component.literal(was ? "Stopped offering a keybind preset." : "No keybind preset was offered."), true);
            return was ? 1 : 0;
        } catch (IOException e) {
            src.sendFailure(Component.literal("Couldn't remove " + PRESET.file() + ": " + e.getMessage()));
            return 0;
        }
    }
}
