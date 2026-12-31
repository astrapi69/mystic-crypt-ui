/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.net.URI;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.JDialog;
import javax.swing.JLabel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The question before a public key is published: what it names, and that Enter does not publish
 */
class PublishingDialogsTest
{

	private static final String TITLE = "Publish the Public Key";

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final List<KeyServer> SERVERS = List.of(
		new HkpServer(URI.create("https://hkp.example.org")),
		new VksServer(URI.create("https://vks.example.org")));

	private OpenToolWindow window;

	@BeforeEach
	void openTheToolWindow() throws Exception
	{
		window = OpenToolWindow.open();
	}

	@AfterEach
	void closeWhatIsOpen() throws Exception
	{
		window.close();
	}

	private FutureTask<Boolean> askWithTheUserIds(final String... userIds)
	{
		return OpenToolWindow.asking(() -> new PublishingDialogs().mayPublish(window.panel(),
			new ChosenPublicKey(FINGERPRINT, new byte[0], List.of(userIds)), SERVERS));
	}

	private static Stream<String> linesOf(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return Stream.ofNullable(label.getText()).filter(text -> !text.isBlank());
		}
		return component instanceof Container container
			? Stream.of(container.getComponents()).flatMap(PublishingDialogsTest::linesOf)
			: Stream.empty();
	}

	@Test
	@DisplayName("the dialog names the servers and the user IDs, and what cannot be taken back")
	void mayPublish_namesWhatEverybodyWillSee() throws Exception
	{
		FutureTask<Boolean> asking = askWithTheUserIds("Release Test <release@example.org>",
			"<html><b>Bold</b>");
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(
			List.of("The public key " + KeyRows.grouped(FINGERPRINT) + " is sent to:",
				"    https://hkp.example.org", "    https://vks.example.org",
				"Everybody can then read these user IDs, with the mail addresses in them:",
				"    Release Test <release@example.org>", "    <html><b>Bold</b>",
				"A key server does not forget a key: this cannot be taken back."),
			EventThread.get(() -> linesOf(dialog).toList()));
		assertEquals("Cancel",
			EventThread.get(() -> dialog.getRootPane().getDefaultButton().getText()),
			"Enter publishes nothing");
		OpenToolWindow.press(dialog, "Cancel");
		assertEquals(false, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@ParameterizedTest(name = "{0}: {1}")
	@CsvSource({ "Publish the Key, true", "Cancel, false" })
	@DisplayName("only the button that says so publishes")
	void mayPublish_isWhatTheButtonSays(final String button, final boolean expected)
		throws Exception
	{
		FutureTask<Boolean> asking = askWithTheUserIds();

		OpenToolWindow.press(OpenToolWindow.shown(TITLE), button);

		assertEquals(expected, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a dialog whose window goes away publishes nothing")
	void mayPublish_isFalseWhenTheWindowGoesAway() throws Exception
	{
		FutureTask<Boolean> asking = askWithTheUserIds();
		OpenToolWindow.shown(TITLE);

		window.closeTheToolWindow();

		assertEquals(false, asking.get(OpenToolWindow.TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}
}
