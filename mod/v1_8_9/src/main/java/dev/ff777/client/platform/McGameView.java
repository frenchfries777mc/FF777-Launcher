package dev.ff777.client.platform;

import dev.ff777.core.game.EffectInfo;
import dev.ff777.core.game.EquipSlot;
import dev.ff777.core.game.GameKey;
import dev.ff777.core.game.GameView;
import dev.ff777.core.game.ItemInfo;
import dev.ff777.core.game.ItemKind;
import dev.ff777.core.game.KeyBindingInfo;
import dev.ff777.core.game.UseKind;
import java.util.ArrayList;
import java.util.Map;
import net.minecraft.util.UseAction;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.Biome;

/**
 * Game state for 1.8.9. Empty slots are {@code null} here, there is no off hand, attack cooldown or totem,
 * and the HUD shows no effect icons of its own.
 */
public final class McGameView implements GameView {
	private static MinecraftClient mc() {
		return MinecraftClient.getInstance();
	}

	@Override
	public int fps() {
		return MinecraftClient.getCurrentFps();
	}

	@Override
	public boolean inWorld() {
		return mc().player != null && mc().world != null;
	}

	@Override
	public double x() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 0 : p.x;
	}

	@Override
	public double y() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 0 : p.y;
	}

	@Override
	public double z() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 0 : p.z;
	}

	@Override
	public String facing() {
		ClientPlayerEntity p = mc().player;
		return p == null ? "north" : p.getHorizontalDirection().getName();
	}

	@Override
	public int pingMs() {
		ClientPlayerEntity p = mc().player;
		ClientPlayNetworkHandler connection = mc().getNetworkHandler();
		if (p == null || connection == null) {
			return -1;
		}
		PlayerListEntry info = connection.getPlayerListEntry(p.getUuid());
		return info == null ? -1 : info.getLatency();
	}

	private static KeyBinding mapping(GameKey key) {
		GameOptions o = mc().options;
		switch (key) {
			case FORWARD: return o.forwardKey;
			case LEFT: return o.leftKey;
			case BACK: return o.backKey;
			case RIGHT: return o.rightKey;
			case JUMP: return o.jumpKey;
			case SNEAK: return o.sneakKey;
			case ATTACK: return o.attackKey;
			default: return o.useKey;
		}
	}

	@Override
	public boolean keyDown(GameKey key) {
		return mapping(key).isPressed();
	}

	@Override
	public String keyLabel(GameKey key) {
		return GameOptions.getFormattedNameForKeyCode(mapping(key).getCode());
	}

	@Override
	public ItemInfo equipment(EquipSlot slot) {
		ClientPlayerEntity p = mc().player;
		if (p == null) {
			return null;
		}
		ItemStack stack;
		switch (slot) {
			case HEAD: stack = p.inventory.armor[3]; break;
			case CHEST: stack = p.inventory.armor[2]; break;
			case LEGS: stack = p.inventory.armor[1]; break;
			case FEET: stack = p.inventory.armor[0]; break;
			case MAINHAND: stack = p.inventory.getMainHandStack(); break;
			default: return null; // no off hand before 1.9
		}
		return stack == null ? null : info(stack);
	}

	static ItemInfo info(ItemStack stack) {
		return new ItemInfo(stack, stack.isDamageable(), stack.getDamage(), stack.getMaxDamage(), stack.count,
			kind(stack), stack.getCustomName());
	}

	static ItemKind kind(ItemStack stack) {
		if (stack == null) {
			return ItemKind.OTHER;
		}
		if (stack.getItem() instanceof BlockItem) {
			return ItemKind.BLOCK;
		}
		if (stack.getItem() == Items.ARROW) {
			return ItemKind.ARROW;
		}
		if (stack.getItem() instanceof BowItem) {
			return ItemKind.RANGED_WEAPON;
		}
		return ItemKind.OTHER;
	}

	@Override
	public boolean dead() {
		ClientPlayerEntity p = mc().player;
		return p != null && p.getHealth() <= 0;
	}

	@Override
	public int hurtTime() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 0 : p.hurtTime;
	}

	@Override
	public boolean flying() {
		ClientPlayerEntity p = mc().player;
		return p != null && p.abilities.flying;
	}

	@Override
	public boolean riding() {
		ClientPlayerEntity p = mc().player;
		return p != null && p.hasVehicle();
	}

	@Override
	public boolean spectator() {
		ClientPlayerEntity p = mc().player;
		return p != null && p.isSpectator();
	}

	/** 1.8 has no attack cooldown (attackCooldown() keeps its always-ready default). */
	@Override
	public boolean hasAttackCooldown() {
		return false;
	}

	@Override
	public boolean firstPerson() {
		return mc().options.perspective == 0;
	}

	@Override
	public int entityHurtTime(Object entity) {
		if (entity instanceof LivingEntity && !((LivingEntity) entity).removed) {
			return ((LivingEntity) entity).hurtTime;
		}
		return -1;
	}

	private interface StackTest {
		boolean matches(ItemStack stack);
	}

	private static int count(StackTest test) {
		ClientPlayerEntity p = mc().player;
		if (p == null) {
			return 0;
		}
		PlayerInventory inv = p.inventory;
		int total = 0;
		for (ItemStack stack : inv.main) {
			if (stack != null && test.matches(stack)) {
				total += stack.count;
			}
		}
		for (ItemStack stack : inv.armor) {
			if (stack != null && test.matches(stack)) {
				total += stack.count;
			}
		}
		return total;
	}

	@Override
	public int countItems(ItemKind kind) {
		return count(stack -> kind(stack) == kind);
	}

	@Override
	public int countLikeHeld() {
		ClientPlayerEntity p = mc().player;
		ItemStack held = p == null ? null : p.inventory.getMainHandStack();
		if (held == null) {
			return 0;
		}
		return count(stack -> stack.getItem() == held.getItem());
	}

	@Override
	public List<EffectInfo> effects() {
		ClientPlayerEntity p = mc().player;
		List<EffectInfo> out = new ArrayList<>();
		if (p == null) {
			return out;
		}
		for (StatusEffectInstance effect : p.getStatusEffectInstances()) {
			int id = effect.getEffectId();
			StatusEffect type = id >= 0 && id < StatusEffect.STATUS_EFFECTS.length ? StatusEffect.STATUS_EFFECTS[id] : null;
			if (type == null || !type.hasIcon()) {
				continue;
			}
			out.add(new EffectInfo(type, I18n.translate(type.getTranslationKey()), effect.getAmplifier(),
				effect.getDuration(), false, !type.isNegative()));
		}
		out.sort((a, b) -> Integer.compare(a.durationTicks, b.durationTicks));
		return out;
	}

	@Override
	public float yaw() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 0f : p.yaw;
	}

	@Override
	public float health() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 20f : p.getHealth();
	}

	@Override
	public float maxHealth() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 20f : p.getMaxHealth();
	}

	@Override
	public float absorption() {
		ClientPlayerEntity p = mc().player;
		return p == null ? 0f : p.getAbsorption();
	}

	@Override
	public boolean hasItemCooldowns() {
		return false;
	}

	@Override
	public int playerCount() {
		ClientPlayNetworkHandler connection = mc().getNetworkHandler();
		return connection == null ? -1 : connection.getPlayerList().size();
	}

	@Override
	public String dimension() {
		ClientPlayerEntity p = mc().player;
		return p == null ? null : "legacy:" + p.dimension;
	}

	@Override
	public int blockLight() {
		ClientPlayerEntity p = mc().player;
		return p == null || mc().world == null ? -1 : mc().world.getLightAtPos(LightType.BLOCK, p.getBlockPos());
	}

	@Override
	public int skyLight() {
		ClientPlayerEntity p = mc().player;
		return p == null || mc().world == null ? -1 : mc().world.getLightAtPos(LightType.SKY, p.getBlockPos());
	}

	/** 1.8.9 has no translated biome names; the F3 screen shows the English name too. */
	@Override
	public String biome() {
		ClientPlayerEntity p = mc().player;
		if (p == null || mc().world == null) {
			return null;
		}
		Biome biome = mc().world.getBiome(p.getBlockPos());
		return biome == null ? null : biome.name;
	}

	@Override
	public String serverAddress() {
		MinecraftClient mc = mc();
		if (mc.player == null || mc.isIntegratedServerRunning()) {
			return null;
		}
		ServerInfo server = mc.getCurrentServerEntry();
		return server == null ? null : server.address;
	}

	@Override
	public boolean hitboxesShown() {
		return mc().getEntityRenderManager().getRenderHitboxes();
	}

	@Override
	public void setHitboxesShown(boolean shown) {
		mc().getEntityRenderManager().setRenderHitboxes(shown);
	}

	@Override
	public String languageCode() {
		// 1.8 writes language codes as en_US; core uses the modern lower-case form.
		return mc().options.language.toLowerCase(Locale.ROOT);
	}

	@Override
	public void setClipboard(String text) {
		net.minecraft.client.gui.screen.Screen.setClipboard(text);
	}

	@Override
	public String playerName() {
		return mc().getSession() == null ? null : mc().getSession().getUsername();
	}

	@Override
	public List<ItemInfo> inventory() {
		ClientPlayerEntity player = mc().player;
		List<ItemInfo> out = new ArrayList<ItemInfo>();
		if (player == null) {
			return out;
		}
		ItemStack[] items = player.inventory.main;
		for (int slot = 9; slot < 36 && slot < items.length; slot++) {
			out.add(items[slot] == null ? null : info(items[slot]));
		}
		return out;
	}

	@Override
	public int emptySlots() {
		ClientPlayerEntity player = mc().player;
		if (player == null) {
			return -1;
		}
		int empty = 0;
		for (ItemStack stack : player.inventory.main) {
			if (stack == null) {
				empty++;
			}
		}
		return empty;
	}

	@Override
	public UseKind useKind() {
		ClientPlayerEntity player = mc().player;
		if (player == null || !player.isUsingItem() || player.getMainHandStack() == null) {
			return UseKind.NONE;
		}
		UseAction action = player.getMainHandStack().getUseAction();
		if (action == UseAction.BOW) {
			return UseKind.BOW;
		}
		// On 1.8, "blocking" is a raised sword.
		return action == UseAction.BLOCK ? UseKind.SHIELD : UseKind.OTHER;
	}

	@Override
	public int useTicks() {
		ClientPlayerEntity player = mc().player;
		return player == null ? 0 : player.getItemUseTicks();
	}

	@Override
	public String worldName() {
		MinecraftClient mc = mc();
		return mc.getServer() == null ? null : mc.getServer().getLevelName();
	}

	@Override
	public String getClipboard() {
		return net.minecraft.client.gui.screen.Screen.getClipboard();
	}

	@Override
	public List<KeyBindingInfo> keyBindings() {
		List<KeyBindingInfo> out = new ArrayList<KeyBindingInfo>();
		for (KeyBinding key : mc().options.allKeys) {
			int code = key.getCode();
			out.add(new KeyBindingInfo(key.getTranslationKey(), I18n.translate(key.getTranslationKey()),
				code == 0 ? "" : String.valueOf(code), GameOptions.getFormattedNameForKeyCode(code)));
		}
		return out;
	}

	@Override
	public void applyKeyBindings(Map<String, String> keys) {
		MinecraftClient mc = mc();
		for (KeyBinding key : mc.options.allKeys) {
			String saved = keys.get(key.getTranslationKey());
			if (saved == null) {
				continue;
			}
			try {
				key.setCode(saved.isEmpty() ? 0 : Integer.parseInt(saved));
			} catch (NumberFormatException ignored) {
				// Not a 1.8 key code: keep the current key.
			}
		}
		KeyBinding.updateKeysByCode();
		mc.options.save();
	}
}
