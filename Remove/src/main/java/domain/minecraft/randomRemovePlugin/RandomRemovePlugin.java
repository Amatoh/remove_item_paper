package domain.minecraft.randomRemovePlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.CommandExecutor;
import org.bukkit.entity.Player;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.Location;
import org.bukkit.scheduler.BukkitRunnable;

public class RandomRemovePlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        CommandExecutor executor = (sender, command, label, args) -> {

            if (args.length < 2) {
                sender.sendMessage("/removeitem <player> <count> [durationSeconds]");
                return true;
            }

            Player target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage("Player not found.");
                return true;
            }

            int count;
            try {
                count = Integer.parseInt(args[1]);
                if (count <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                sender.sendMessage("Count must be a positive number.");
                return true;
            }

            int durationSeconds = 1;
            if (args.length >= 3) {
                try {
                    durationSeconds = Integer.parseInt(args[2]);
                    if (durationSeconds <= 0) throw new NumberFormatException();
                } catch (NumberFormatException e) {
                    sender.sendMessage("Duration must be a positive number. Using default 1 second.");
                    durationSeconds = 1;
                }
            }

            ItemStack[] inventory = target.getInventory().getContents();
            List<Integer> filledSlots = new ArrayList<>();

            for (int i = 0; i < inventory.length; i++) {
                if (inventory[i] != null && !inventory[i].getType().isAir()) {
                    filledSlots.add(i);
                }
            }

            if (filledSlots.isEmpty()) {
                sender.sendMessage("No items to remove.");
                return true;
            }

            Random random = new Random();
            int removed = 0;
            ItemStack firstRemovedItem = null;

            while (removed < count && !filledSlots.isEmpty()) {
                int slot = filledSlots.remove(random.nextInt(filledSlots.size()));
                ItemStack removedItem = inventory[slot];
                inventory[slot] = null;
                if (firstRemovedItem == null) firstRemovedItem = removedItem;
                removed++;
            }

            target.getInventory().setContents(inventory);

            if (firstRemovedItem != null) {
                showRemoveEffect(target, firstRemovedItem, removed, durationSeconds);
            }

            return true;
        };

        Objects.requireNonNull(getCommand("removeitem")).setExecutor(executor);
    }

    private void showRemoveEffect(Player player, ItemStack item, int totalRemoved, int durationSeconds) {
        if (item == null || item.getType().isAir()) return;

        Location spawnLoc = player.getEyeLocation().clone().add(player.getEyeLocation().getDirection().normalize().multiply(1.5));
        ItemDisplay display = player.getWorld().spawn(spawnLoc, ItemDisplay.class);
        display.setItemStack(item.clone());

        // ActionBar表示
        Component itemName = Optional.ofNullable(item.getItemMeta())
                .map(ItemMeta::displayName)
                .orElseGet(() -> Component.text(item.getType().name().toLowerCase().replace("_", " "), NamedTextColor.WHITE));

        Component message = Component.text("Lost: ", NamedTextColor.RED)
                .append(itemName)
                .append(Component.text(" x" + item.getAmount(), NamedTextColor.WHITE));

        if (totalRemoved > 1) {
            message = message.append(Component.text(" (+" + (totalRemoved - 1) + " more)", NamedTextColor.GRAY));
        }

        player.sendActionBar(message);
        player.playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        player.spawnParticle(Particle.TOTEM_OF_UNDYING, player.getLocation().add(0, 1.2, 0), 60, 0.6, 0.6, 0.6, 0.1);

        // 追従タスク
        new BukkitRunnable() {
            int ticks = 0;
            final int maxTicks = durationSeconds * 20;

            @Override
            public void run() {
                if (!display.isValid() || ticks >= maxTicks) {
                    display.remove();
                    cancel();
                    return;
                }

                Location eye = player.getEyeLocation().clone();
                Location newLoc = eye.add(eye.getDirection().normalize().multiply(1.5));
                display.teleport(newLoc);

                float yaw = eye.getYaw() + 180f;
                float pitch = -eye.getPitch();
                display.setRotation(yaw, pitch);

                ticks++;
            }
        }.runTaskTimer(this, 0L, 1L);
    }
}
