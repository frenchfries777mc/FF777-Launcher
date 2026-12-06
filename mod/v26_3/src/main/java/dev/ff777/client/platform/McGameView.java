package dev.ff777.client.platform;

import dev.ff777.core.game.EquipSlot;
import dev.ff777.core.game.GameKey;
import dev.ff777.core.game.GameView;
import dev.ff777.core.game.ItemInfo;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class McGameView implements GameView {
	private static Minecraft mc() {
		return Minecraft.getInstance();
	}

	@Override
	public int fps() {
		return mc().getFps();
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
		var o = mc().options;
		return switch (key) {
			case FORWARD -> o.keyUp;
			case LEFT -> o.keyLeft;
			case BACK -> o.keyDown;
			case RIGHT -> o.keyRight;
			case JUMP -> o.keyJump;
			case SNEAK -> o.keyShift;
			case ATTACK -> o.keyAttack;
			case USE -> o.keyUse;
		};
	}

	@Override
	public boolean keyDown(GameKey key) {
		return mapping(key).isDown();
	}

	@Override
	public String keyLabel(GameKey key) {
		return mapping(key).getTranslatedKeyMessage().getString();
	}

	@Override
	public ItemInfo equipment(EquipSlot slot) {
		LocalPlayer p = mc().player;
		if (p == null) {
			return null;
		}
		EquipmentSlot mcSlot = switch (slot) {
			case HEAD -> EquipmentSlot.HEAD;
			case CHEST -> EquipmentSlot.CHEST;
			case LEGS -> EquipmentSlot.LEGS;
			case FEET -> EquipmentSlot.FEET;
			case MAINHAND -> EquipmentSlot.MAINHAND;
			case OFFHAND -> EquipmentSlot.OFFHAND;
		};
		ItemStack stack = p.getItemBySlot(mcSlot);
		if (stack.isEmpty()) {
			return null;
		}
		return new ItemInfo(stack, stack.isDamageableItem(), stack.getDamageValue(), stack.getMaxDamage(), stack.getCount());
	}

	@Override
	public String languageCode() {
		return mc().options.languageCode;
	}
}
