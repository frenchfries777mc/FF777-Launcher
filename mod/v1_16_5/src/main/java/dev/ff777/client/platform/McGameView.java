package dev.ff777.client.platform;

import dev.ff777.client.mixin.MinecraftAccessor;
import dev.ff777.core.game.EffectInfo;
import dev.ff777.core.game.EquipSlot;
import dev.ff777.core.game.GameKey;
import dev.ff777.core.game.GameView;
import dev.ff777.core.game.ItemInfo;
import dev.ff777.core.game.ItemKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;

/** Game state for 1.16.5 (Java 8: no pattern matching or switch expressions). */
public final class McGameView implements GameView {
	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	@Override
	public int fps() {
		return MinecraftAccessor.ff777$fps();
	}

	@Override
	public boolean inWorld() {
		return mc().player != null && mc().level != null;
	}

	@Override
	public double x() {
		LocalPlayer p = mc().player;
		return p == null ? 0 : p.getX();
	}

	@Override
	public double y() {
		LocalPlayer p = mc().player;
		return p == null ? 0 : p.getY();
	}

	@Override
	public double z() {
		LocalPlayer p = mc().player;
		return p == null ? 0 : p.getZ();
	}

	@Override
	public String facing() {
		LocalPlayer p = mc().player;
		return p == null ? "north" : p.getDirection().getName();
	}

	@Override
	public int pingMs() {
		LocalPlayer p = mc().player;
		ClientPacketListener connection = mc().getConnection();
		if (p == null || connection == null) {
			return -1;
		}
		PlayerInfo info = connection.getPlayerInfo(p.getUUID());
		return info == null ? -1 : info.getLatency();
	}

	private static KeyMapping mapping(GameKey key) {
		Options o = mc().options;
		switch (key) {
			case FORWARD: return o.keyUp;
			case LEFT: return o.keyLeft;
			case BACK: return o.keyDown;
			case RIGHT: return o.keyRight;
			case JUMP: return o.keyJump;
			case SNEAK: return o.keyShift;
			case ATTACK: return o.keyAttack;
			default: return o.keyUse;
		}
	}

	@Override
	public boolean keyDown(GameKey key) {
		return mapping(key).isDown();
	}

	@Override
	public String keyLabel(GameKey key) {
		return mapping(key).getTranslatedKeyMessage().getString();
	}

	private static EquipmentSlot toMc(EquipSlot slot) {
		switch (slot) {
			case HEAD: return EquipmentSlot.HEAD;
			case CHEST: return EquipmentSlot.CHEST;
			case LEGS: return EquipmentSlot.LEGS;
			case FEET: return EquipmentSlot.FEET;
			case MAINHAND: return EquipmentSlot.MAINHAND;
			default: return EquipmentSlot.OFFHAND;
		}
	}

	@Override
	public ItemInfo equipment(EquipSlot slot) {
		LocalPlayer p = mc().player;
		if (p == null) {
			return null;
		}
		ItemStack stack = p.getItemBySlot(toMc(slot));
		if (stack.isEmpty()) {
			return null;
		}
		return info(stack);
	}

	static ItemInfo info(ItemStack stack) {
		return new ItemInfo(stack, stack.isDamageableItem(), stack.getDamageValue(), stack.getMaxDamage(), stack.getCount(),
			kind(stack), stack.getHoverName().getString());
	}

	static ItemKind kind(ItemStack stack) {
		if (stack.isEmpty()) {
			return ItemKind.OTHER;
		}
		if (stack.getItem() instanceof BlockItem) {
			return ItemKind.BLOCK;
		}
		if (stack.getItem() instanceof ArrowItem) {
			return ItemKind.ARROW;
		}
		if (stack.getItem() == Items.TOTEM_OF_UNDYING) {
			return ItemKind.TOTEM;
		}
		if (stack.getItem() instanceof ProjectileWeaponItem) {
			return ItemKind.RANGED_WEAPON;
		}
		return ItemKind.OTHER;
	}

	@Override
	public boolean dead() {
		LocalPlayer p = mc().player;
		return p != null && p.isDeadOrDying();
	}

	@Override
	public int hurtTime() {
		LocalPlayer p = mc().player;
		return p == null ? 0 : p.hurtTime;
	}

	@Override
	public boolean flying() {
		LocalPlayer p = mc().player;
		return p != null && (p.abilities.flying || p.isFallFlying());
	}

	@Override
	public boolean riding() {
		LocalPlayer p = mc().player;
		return p != null && p.isPassenger();
	}

	@Override
	public boolean spectator() {
		LocalPlayer p = mc().player;
		return p != null && p.isSpectator();
	}

	@Override
	public float attackCooldown() {
		LocalPlayer p = mc().player;
		return p == null ? 1f : p.getAttackStrengthScale(0f);
	}

	@Override
	public boolean firstPerson() {
		return mc().options.getCameraType().isFirstPerson();
	}

	@Override
	public int entityHurtTime(Object entity) {
		if (entity instanceof LivingEntity && !((LivingEntity) entity).removed) {
			return ((LivingEntity) entity).hurtTime;
		}
		return -1;
	}

	@Override
	public int countItems(ItemKind kind) {
		LocalPlayer p = mc().player;
		if (p == null) {
			return 0;
		}
		Inventory inv = p.inventory;
		int total = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && kind(stack) == kind) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@Override
	public int countLikeHeld() {
		LocalPlayer p = mc().player;
		if (p == null) {
			return 0;
		}
		ItemStack held = p.getMainHandItem();
		if (held.isEmpty()) {
			return 0;
		}
		Inventory inv = p.inventory;
		int total = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!stack.isEmpty() && stack.getItem() == held.getItem()) {
				total += stack.getCount();
			}
		}
		return total;
	}

	@Override
	public List<EffectInfo> effects() {
		LocalPlayer p = mc().player;
		List<EffectInfo> out = new ArrayList<>();
		if (p == null) {
			return out;
		}
		for (MobEffectInstance effect : p.getActiveEffects()) {
			if (!effect.showIcon()) {
				continue;
			}
			MobEffect type = effect.getEffect();
			// 1.16 has no infinite effects; very long ones are still shown with their time.
			out.add(new EffectInfo(type, type.getDisplayName().getString(), effect.getAmplifier(),
				effect.getDuration(), false, type.isBeneficial()));
		}
		out.sort((a, b) -> Integer.compare(a.durationTicks, b.durationTicks));
		return out;
	}

	@Override
	public String serverAddress() {
		Minecraft mc = mc();
		if (mc.player == null || mc.isLocalServer()) {
			return null;
		}
		ServerData server = mc.getCurrentServer();
		return server == null ? null : server.ip;
	}

	@Override
	public boolean hitboxesShown() {
		return mc().getEntityRenderDispatcher().shouldRenderHitBoxes();
	}

	@Override
	public void setHitboxesShown(boolean shown) {
		mc().getEntityRenderDispatcher().setRenderHitBoxes(shown);
	}

	@Override
	public String languageCode() {
		return mc().options.languageCode;
	}
}
