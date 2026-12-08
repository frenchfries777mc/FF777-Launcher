package dev.ff777.core.module;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChatScreenshotTest {
	@Test
	void repeatedMessagesFold() {
		ChatModule chat = new ChatModule();
		assertEquals(1, chat.onMessage("hello", 0));
		assertEquals(2, chat.onMessage("hello", 0));
		assertEquals(3, chat.onMessage("hello", 0));
		assertEquals(1, chat.onMessage("bye", 0));
		assertEquals(1, chat.onMessage("hello", 0));
		List<ChatModule.Entry> recent = chat.recent();
		assertEquals(3, recent.size(), "folded lines are one entry");
		assertEquals(3, recent.get(0).count);
		chat.onChatCleared();
		assertEquals(1, chat.onMessage("hello", 0));
		assertEquals(" (x3)", ChatModule.countSuffix(3));
	}

	@Test
	void historyFollowsTheModule() {
		ChatModule chat = new ChatModule();
		assertEquals(500, chat.historyLimit());
		chat.setEnabled(false);
		assertEquals(ChatModule.VANILLA_HISTORY, chat.historyLimit());
		assertEquals(1, chat.onMessage("x", 0));
		assertEquals(1, chat.onMessage("x", 0), "no folding while off");
	}

	@Test
	void clipboardCommandsPassThePathAsAnArgument() {
		String path = "C:\\Users\\a'b\\screenshots\\2026.png";
		List<String> win = ScreenshotModule.clipboardCommand("Windows 11", path, null);
		assertEquals("powershell", win.get(0));
		assertEquals(path, win.get(win.size() - 1));
		assertTrue(!win.get(win.size() - 2).contains(path), "the path is never part of the script");
		List<String> mac = ScreenshotModule.clipboardCommand("Mac OS X", "/tmp/a.png", null);
		assertEquals("osascript", mac.get(0));
		assertEquals("/tmp/a.png", mac.get(mac.size() - 1));
		assertEquals("xclip", ScreenshotModule.clipboardCommand("Linux", "/tmp/a.png", "xclip").get(0));
		assertNull(ScreenshotModule.clipboardCommand("Linux", "/tmp/a.png", null));
	}

	@Test
	void pingColors() {
		assertEquals(0xFF55FF55, TabPingModule.color(30));
		assertEquals(0xFFFF5555, TabPingModule.color(400));
	}
}
