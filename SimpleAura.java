package com.example.simpleaura;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.Locale;
import java.util.UUID;

@Mod(modid = "simpleaura", name = "Simple KillAura", version = "1.0",
        clientSideOnly = true, acceptableRemoteVersions = "*")
public class SimpleAura {

    /** Gioi han tam danh (block). Server vanilla tu choi don danh xa hon 6. */
    private static final double MIN_RANGE = 3.0;
    private static final double MAX_RANGE = 6.0;
    /** Tam voi mac dinh cua Forge, phan vuot qua duoc cong vao tam danh. */
    private static final double DEFAULT_REACH = 5.0;

    /**
     * Server tu choi don danh thuong vao muc tieu bi che neu cach tu 3 block tro len.
     * O the gioi cua chinh minh, mod cho server noi bo ra don truc tiep.
     */
    private static final double WALL_RANGE = 3.0;

    private double baseRange = 4.0;
    private boolean throughWalls = true;

    /** Mob KHONG bi danh: ghi mot phan ten, chu thuong. Vi du: {"aegis", "ten_khac"} */
    private static final String[] IGNORED = {"aegis"};

    private final KeyBinding toggleKey =
            new KeyBinding("Bat/tat KillAura", Keyboard.KEY_K, "Simple KillAura");

    private final KeyBinding rangeUpKey =
            new KeyBinding("Tang tam danh", Keyboard.KEY_RBRACKET, "Simple KillAura");
    private final KeyBinding rangeDownKey =
            new KeyBinding("Giam tam danh", Keyboard.KEY_LBRACKET, "Simple KillAura");

    private final KeyBinding wallKey = new KeyBinding(
            "Bat/tat danh xuyen tuong", Keyboard.KEY_BACKSLASH, "Simple KillAura");

    private boolean enabled = false;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        ClientRegistry.registerKeyBinding(toggleKey);
        ClientRegistry.registerKeyBinding(rangeUpKey);
        ClientRegistry.registerKeyBinding(rangeDownKey);
        ClientRegistry.registerKeyBinding(wallKey);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (toggleKey.isPressed()) {
            enabled = !enabled;
            showMessage(mc, "KillAura: " + (enabled ? "BAT" : "TAT"));
        }
        if (rangeUpKey.isPressed()) {
            changeRange(mc, 0.5);
        }
        if (rangeDownKey.isPressed()) {
            changeRange(mc, -0.5);
        }
        if (wallKey.isPressed()) {
            throughWalls = !throughWalls;
            showMessage(mc, "Xuyen tuong: " + (throughWalls ? "BAT" : "TAT"));
        }
    }

    private void changeRange(Minecraft mc, double amount) {
        baseRange = Math.max(MIN_RANGE, Math.min(MAX_RANGE, baseRange + amount));
        if (mc.player != null) {
            showMessage(mc, "Tam danh: " + baseRange + " (thuc te: " + getRange(mc) + ")");
        }
    }

    /** Tam danh da chon + phan tam voi duoc vu khi/bauble cong them. */
    private double getRange(Minecraft mc) {
        double reach = mc.player.getEntityAttribute(EntityPlayer.REACH_DISTANCE)
                .getAttributeValue();
        double bonus = Math.max(0.0, reach - DEFAULT_REACH);
        return Math.min(MAX_RANGE, baseRange + bonus);
    }

    private void showMessage(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.sendStatusMessage(new TextComponentString(text), true);
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !enabled) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.playerController == null) {
            return;
        }
        // Khong danh khi dang mo giao dien hoac da chet (van danh khi an/uong/do khien)
        if (mc.currentScreen != null || !mc.player.isEntityAlive()
                || mc.player.isSpectator()) {
            return;
        }
        // Cho thanh hoi chieu day de gay du sat thuong
        if (mc.player.getCooledAttackStrength(0.0F) < 1.0F) {
            return;
        }

        EntityLivingBase target = findTarget(mc);
        if (target != null) {
            attack(mc, target);
        }
    }

    private void attack(Minecraft mc, EntityLivingBase target) {
        IntegratedServer server = mc.getIntegratedServer();
        boolean blockedAndFar = !mc.player.canEntityBeSeen(target)
                && mc.player.getDistance(target) >= WALL_RANGE;
        if (!blockedAndFar || server == null) {
            mc.playerController.attackEntity(mc.player, target);
            mc.player.swingArm(EnumHand.MAIN_HAND);
            return;
        }

        final UUID playerId = mc.player.getUniqueID();
        final int targetId = target.getEntityId();
        mc.player.resetCooldown();
        server.addScheduledTask(() -> {
            EntityPlayerMP serverPlayer = server.getPlayerList().getPlayerByUUID(playerId);
            if (serverPlayer == null) {
                return;
            }
            Entity serverTarget = serverPlayer.world.getEntityByID(targetId);
            if (serverTarget != null && serverTarget.isEntityAlive()) {
                serverPlayer.attackTargetEntityWithCurrentItem(serverTarget);
            }
            // Vung tay sau khi danh, neu khong thanh hoi chieu bi dat lai truoc don
            mc.addScheduledTask(() -> {
                if (mc.player != null) {
                    mc.player.swingArm(EnumHand.MAIN_HAND);
                }
            });
        });
    }

    private EntityLivingBase findTarget(Minecraft mc) {
        EntityLivingBase best = null;
        double bestDistance = getRange(mc);

        for (Entity entity : mc.world.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || !isHostile(entity)) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            double distance = mc.player.getDistance(living);
            boolean reachable = mc.player.canEntityBeSeen(living)
                    || (throughWalls
                    && (distance < WALL_RANGE || mc.getIntegratedServer() != null));
            if (living.isEntityAlive() && distance <= bestDistance && reachable) {
                best = living;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** So voi ca ID (vd "mod:ten_mob") va ten hien thi cua mob. */
    private boolean isIgnored(Entity entity) {
        String names = (EntityList.getKey(entity) + " " + entity.getName())
                .toLowerCase(Locale.ROOT);
        for (String ignored : IGNORED) {
            if (names.contains(ignored)) {
                return true;
            }
        }
        return false;
    }

    private boolean isHostile(Entity entity) {
        if (entity instanceof EntityPlayer || isIgnored(entity)) {
            return false;
        }
        // Quai trung lap: danh vao se choc gian ca bay
        if (entity instanceof EntityPigZombie || entity instanceof EntityEnderman) {
            return false;
        }
        // Bo qua thu da thuan hoa
        if (entity instanceof IEntityOwnable && ((IEntityOwnable) entity).getOwnerId() != null) {
            return false;
        }
        return entity instanceof IMob
                || entity.isCreatureType(EnumCreatureType.MONSTER, false);
    }
}
