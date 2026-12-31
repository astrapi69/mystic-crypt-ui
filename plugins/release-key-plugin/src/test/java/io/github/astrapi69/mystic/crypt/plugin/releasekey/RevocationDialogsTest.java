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

import static io.github.astrapi69.mystic.crypt.plugin.releasekey.NamedComponents.named;
import static io.github.astrapi69.mystic.crypt.plugin.releasekey.OpenToolWindow.TIMEOUT_SECONDS;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The dialog before a revocation: it says what cannot be taken back, before the passphrase is typed
 */
class RevocationDialogsTest
{

	private static final String TITLE = "Key passphrase";

	private static final String PRIMARY_KEY = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String SUBKEY = "89ABCDEF0123456789ABCDEF0123456789ABCDEF";

	/** Made up for this run */
	private final String typed = "throwaway-" + UUID.randomUUID();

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

	private FutureTask<Optional<char[]>> askForThePassphrase(final RevocationReason reason,
		final boolean leavesNoneThatSigns)
	{
		return OpenToolWindow.asking(() -> new RevocationDialogs().passphrase(window.panel(),
			new RevocationTask(Path.of("/home/gnupg"), PRIMARY_KEY, SUBKEY, reason,
				Path.of("/medium/primary.asc"), Path.of("/medium/revoked.asc"),
				leavesNoneThatSigns)));
	}

	private static Stream<String> linesOf(final Component component)
	{
		if (component instanceof JLabel label)
		{
			return Stream.ofNullable(label.getText()).filter(text -> !text.isBlank());
		}
		return component instanceof Container container
			? Stream.of(container.getComponents()).flatMap(RevocationDialogsTest::linesOf)
			: Stream.empty();
	}

	private static Stream<Arguments> revocations()
	{
		String subkey = "The subkey " + KeyRows.grouped(SUBKEY);
		List<String> replaced = List.of(subkey + " is revoked as superseded.",
			"What it signed before still counts, and nothing it signs from now on does.",
			"If somebody else may have its secret part, this is the wrong reason: cancel and choose "
				+ "the other one.",
			"Once the new file is imported or published, it cannot be taken back.");
		List<String> inOtherHands = List.of(
			subkey + " is revoked because somebody else has it or may have it.",
			"Nothing it ever signed counts any more, the releases you published among them.",
			"If it was only replaced, this is the wrong reason: cancel and choose the other one.",
			"Once the new file is imported or published, it cannot be taken back.");
		return Stream.of(Arguments.of(RevocationReason.REPLACED, false, replaced),
			Arguments.of(RevocationReason.REPLACED, true,
				and(replaced, "No other subkey of this key can sign now: make a new one first.")),
			Arguments.of(RevocationReason.IN_OTHER_HANDS, false, inOtherHands),
			Arguments.of(RevocationReason.IN_OTHER_HANDS, true, and(inOtherHands,
				"No other subkey of this key can sign now: make a new one right afterwards.")));
	}

	private static List<String> and(final List<String> lines, final String last)
	{
		return Stream.concat(lines.stream(), Stream.of(last)).toList();
	}

	@ParameterizedTest(name = "{0}, no other subkey can sign: {1}")
	@MethodSource("revocations")
	@DisplayName("the dialog says what the revocation means for its reason, and warns when no other subkey can sign")
	void passphrase_saysWhatCannotBeTakenBack(final RevocationReason reason,
		final boolean leavesNoneThatSigns, final List<String> meaning) throws Exception
	{
		List<String> expected = new ArrayList<>(meaning);
		expected.add("Type the passphrase of the primary key " + KeyRows.grouped(PRIMARY_KEY));
		expected.add("It is used for this one step and not kept.");
		FutureTask<Optional<char[]>> asking = askForThePassphrase(reason, leavesNoneThatSigns);
		JDialog dialog = OpenToolWindow.shown(TITLE);

		assertEquals(expected, EventThread.get(() -> linesOf(dialog).toList()));
		SwingUtilities.invokeAndWait(
			() -> named(dialog, "txtAskedPassphrase", JPasswordField.class).setText(typed));
		OpenToolWindow.press(dialog, "Revoke the Subkey");

		assertArrayEquals(typed.toCharArray(),
			asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).orElseThrow());
	}

	@Test
	@DisplayName("Cancel gives nothing")
	void passphrase_isEmptyWhenCancelled() throws Exception
	{
		FutureTask<Optional<char[]>> asking = askForThePassphrase(RevocationReason.REPLACED, true);

		OpenToolWindow.press(OpenToolWindow.shown(TITLE), "Cancel");

		assertTrue(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).isEmpty());
	}
}
