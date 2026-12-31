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
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigner;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSigningRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * The window that signs a file: what it asks and in which order, what it holds in its model, and
 * what it says
 */
class SignFilePanelTest
{

	/** The hardened process starts a JVM, which takes seconds on a busy machine */
	private static final long TIMEOUT_SECONDS = 120;

	@TempDir
	static Path homes;

	private static ThrowawayGnuPgHome home;

	private static String release;

	private static String subkey;

	@TempDir
	Path directory;

	@TempDir
	File configurationDirectory;

	private Path file;

	/** What the window asked, in the order it asked */
	private final List<String> asked = new ArrayList<>();

	@BeforeAll
	static void writeTheHomeWithGpg() throws IOException
	{
		home = ThrowawayGnuPgHome.create(homes.resolve("home"));
		release = home.generate("Release Test <release@example.org>", "ed25519", "sign,cert", "0");
		home.addSubkey(release, "ed25519", "sign", "1y");
		subkey = home.listKeys().stream().filter(key -> !key.primary()).findFirst().orElseThrow()
			.fingerprint();
		home.takePrimaryOffline(release);
	}

	@AfterAll
	static void stopTheAgent() throws IOException
	{
		home.close();
	}

	@BeforeEach
	void configureTheThrowawayHome() throws IOException
	{
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
		ReleaseKeySettingsContribution contribution = new ReleaseKeySettingsContribution();
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(),
			Map.of(ReleaseKeySettingsContribution.KEY_GNUPG_HOME, home.directory().toString()));
		file = Files.writeString(directory.resolve("notes.txt"), "what is signed\n");
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	/** Answers what the window asks and writes down that it asked */
	private SigningQuestions answering(final boolean replace, final char[] passphrase)
	{
		return new SigningQuestions()
		{
			@Override
			public boolean mayReplace(final JComponent parent, final Path signature)
			{
				asked.add("replace " + signature.getFileName());
				return replace;
			}

			@Override
			public Optional<char[]> passphrase(final JComponent parent,
				final OpenPgpSigningRequest request)
			{
				asked.add("passphrase of " + request.fingerprint());
				return Optional.ofNullable(passphrase);
			}
		};
	}

	/** A signer for the cases in which nothing may be signed */
	private static OpenPgpSigner signingNothing()
	{
		return (request, passphrase) -> {
			throw new AssertionError("nothing is signed here");
		};
	}

	@Test
	@DisplayName("the configured home is read as the window opens, and its only signing key is "
		+ "chosen")
	void opening_choosesTheOnlySigningKey() throws Exception
	{
		SignFilePanel panel = onTheEventThread(
			() -> new SignFilePanel(signingNothing(), answering(false, null)));

		assertEquals(home.directory().toString(), panel.getModelObject().getGnuPgHomePath());
		assertEquals(subkey, panel.getModelObject().getChosenKey().fingerprint());
		assertEquals(panel.getModelObject().getChosenKey(),
			named(panel, "cmbSigningKey", JComboBox.class).getSelectedItem());
		assertEquals("1 signing key(s) in " + home.directory(),
			textOf(panel, "lblSigningKeys", JLabel.class));
	}

	@Test
	@DisplayName("with two signing keys none is chosen for the user, and a choice lands in the "
		+ "model")
	void readingTwoKeys_choosesNone() throws Exception
	{
		try (ThrowawayGnuPgHome twoKeys = ThrowawayGnuPgHome.create(directory.resolve("two-keys")))
		{
			twoKeys.generate("First <first@example.org>", "ed25519", "sign,cert", "0");
			String second = twoKeys.generate("Second <second@example.org>", "ed25519", "sign,cert",
				"0");
			SignFilePanel panel = onTheEventThread(
				() -> new SignFilePanel(signingNothing(), answering(false, null)));

			SwingUtilities.invokeAndWait(() -> {
				named(panel, "txtSigningHome", JTextField.class)
					.setText(twoKeys.directory().toString());
				named(panel, "btnReadSigningKeys", JButton.class).doClick();
				named(panel, "txtFileToSign", JTextField.class).setText(file.toString());
				named(panel, "btnSign", JButton.class).doClick();
			});

			assertNull(panel.getModelObject().getChosenKey());
			assertEquals("choose the key that signs",
				textOf(panel, "txtSigningDetails", JTextArea.class));
			assertEquals(List.of(), asked,
				"no passphrase is asked for as long as no key is chosen");

			SwingUtilities.invokeAndWait(() -> {
				JComboBox<?> keys = named(panel, "cmbSigningKey", JComboBox.class);
				for (int index = 0; index < keys.getItemCount(); index++)
				{
					if (((SigningKey)keys.getItemAt(index)).fingerprint().equals(second))
					{
						keys.setSelectedIndex(index);
					}
				}
			});
			assertEquals(second, panel.getModelObject().getChosenKey().fingerprint());
		}
	}

	@ParameterizedTest(name = "the key {0}")
	@ValueSource(strings = { "B234", "7234" })
	@DisplayName("a character typed in the list chooses the key whose fingerprint begins with it")
	void aCharacterTypedInTheList_choosesTheKeyThatBeginsWithIt(final String start) throws Exception
	{
		SigningKey typed = aKeyWith(start);
		SignFilePanel panel = onTheEventThread(
			() -> new SignFilePanel(signingNothing(), answering(false, null)));

		SwingUtilities.invokeAndWait(() -> {
			@SuppressWarnings("unchecked")
			JComboBox<SigningKey> keys = named(panel, "cmbSigningKey", JComboBox.class);
			keys.setModel(new DefaultComboBoxModel<>(
				new SigningKey[] { aKeyWith("5234"), aKeyWith("B234"), aKeyWith("7234") }));
			keys.selectWithKeyChar(start.charAt(0));
		});

		assertEquals(typed, panel.getModelObject().getChosenKey());
	}

	private static SigningKey aKeyWith(final String start)
	{
		return new SigningKey(start.repeat(10), true, "ed25519", null, "");
	}

	@Test
	@DisplayName("the window shows beside which file the signature goes while the name is typed")
	void typingAFile_showsWhereTheSignatureGoes() throws Exception
	{
		SignFilePanel panel = onTheEventThread(
			() -> new SignFilePanel(signingNothing(), answering(false, null)));

		SwingUtilities.invokeAndWait(
			() -> named(panel, "txtFileToSign", JTextField.class).setText(file.toString()));
		assertEquals(file + ".asc", textOf(panel, "txtSignatureTarget", JTextField.class));
		assertEquals(file.toString(), panel.getModelObject().getFile());
		assertEquals(file + ".asc", panel.getModelObject().getSignature());

		SwingUtilities
			.invokeAndWait(() -> named(panel, "txtFileToSign", JTextField.class).setText(""));
		assertEquals("", textOf(panel, "txtSignatureTarget", JTextField.class));
	}

	@Test
	@DisplayName("without a file nothing is asked")
	void signingNoFile_asksNothing() throws Exception
	{
		SignFilePanel panel = onTheEventThread(
			() -> new SignFilePanel(signingNothing(), answering(false, null)));

		SwingUtilities.invokeAndWait(() -> named(panel, "btnSign", JButton.class).doClick());

		assertEquals("Not signed", textOf(panel, "lblSigningResult", JLabel.class));
		assertEquals("choose the file to sign",
			textOf(panel, "txtSigningDetails", JTextArea.class));
		assertEquals(List.of(), asked);
	}

	@Test
	@DisplayName("a signature the user wants to keep is kept, and no passphrase is asked for")
	void keepingTheSignature_leavesItAsItIs() throws Exception
	{
		Path signature = Files.writeString(directory.resolve("notes.txt.asc"), "an earlier one");
		SignFilePanel panel = panelFor(signingNothing(), answering(false, null));

		SwingUtilities.invokeAndWait(() -> named(panel, "btnSign", JButton.class).doClick());

		assertEquals(List.of("replace notes.txt.asc"), asked);
		assertEquals("the signature that was there is kept",
			textOf(panel, "txtSigningDetails", JTextArea.class));
		assertEquals("an earlier one", Files.readString(signature));
	}

	@Test
	@DisplayName("a signature that appears while the passphrase is typed is asked about too, and "
		+ "kept when the user wants to keep it")
	void aSignatureThatAppearsMeanwhile_isAskedAbout() throws Exception
	{
		Path signature = directory.resolve("notes.txt.asc");
		char[] passphrase = home.passphrase();
		SigningQuestions typing = answering(false, passphrase);
		SignFilePanel panel = panelFor(signingNothing(), new SigningQuestions()
		{
			@Override
			public boolean mayReplace(final JComponent parent, final Path existing)
			{
				return typing.mayReplace(parent, existing);
			}

			@Override
			public Optional<char[]> passphrase(final JComponent parent,
				final OpenPgpSigningRequest request)
			{
				write(signature, "made by another program");
				return typing.passphrase(parent, request);
			}
		});

		SwingUtilities.invokeAndWait(() -> named(panel, "btnSign", JButton.class).doClick());

		assertEquals(List.of("passphrase of " + subkey, "replace notes.txt.asc"), asked);
		assertEquals("the signature that was there is kept",
			textOf(panel, "txtSigningDetails", JTextArea.class));
		assertEquals("made by another program", Files.readString(signature));
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten although nothing was signed");
		assertTrue(onTheEventThread(() -> named(panel, "btnSign", JButton.class).isEnabled()));
	}

	private static void write(final Path file, final String text)
	{
		try
		{
			Files.writeString(file, text);
		}
		catch (IOException exception)
		{
			throw new UncheckedIOException(exception);
		}
	}

	@Test
	@DisplayName("a cancelled passphrase signs nothing")
	void cancellingThePassphrase_signsNothing() throws Exception
	{
		SignFilePanel panel = panelFor(signingNothing(), answering(false, null));

		SwingUtilities.invokeAndWait(() -> named(panel, "btnSign", JButton.class).doClick());

		assertEquals(List.of("passphrase of " + subkey), asked);
		assertEquals("Not signed", textOf(panel, "lblSigningResult", JLabel.class));
		assertEquals("no passphrase was given",
			textOf(panel, "txtSigningDetails", JTextArea.class));
		assertTrue(onTheEventThread(() -> named(panel, "btnSign", JButton.class).isEnabled()));
	}

	@Test
	@DisplayName("the hardened process signs, gpg accepts the signature, and an earlier one is "
		+ "replaced when the user says so")
	void signing_writesASignatureGpgAccepts() throws Exception
	{
		Files.writeString(directory.resolve("notes.txt.asc"), "an earlier one");
		char[] passphrase = home.passphrase();
		SignFilePanel panel = panelFor(ApplicationSigner.load(), answering(true, passphrase));

		SwingUtilities.invokeAndWait(() -> named(panel, "btnSign", JButton.class).doClick());
		awaitTheAnswer(panel);

		assertEquals(List.of("replace notes.txt.asc", "passphrase of " + subkey), asked);
		assertEquals("Signed, and the signature is valid: " + file + ".asc",
			textOf(panel, "lblSigningResult", JLabel.class),
			textOf(panel, "txtSigningDetails", JTextArea.class));
		assertTrue(panel.getModelObject().getReport().signed());
		home.verify(directory.resolve("notes.txt.asc"), file);
		assertArrayEquals(new char[passphrase.length], passphrase,
			"the passphrase is overwritten once it was used");
	}

	@Test
	@DisplayName("the window stays usable while it signs, with the button off, and a failure is "
		+ "shown")
	void failing_isShownAndTheButtonComesBack() throws Exception
	{
		CountDownLatch looked = new CountDownLatch(1);
		SignFilePanel panel = panelFor((request, passphrase) -> {
			await(looked);
			throw new IOException("the process could not be started");
		}, answering(false, home.passphrase()));

		SwingUtilities.invokeAndWait(() -> named(panel, "btnSign", JButton.class).doClick());
		assertEquals("Signing, this takes a few seconds",
			textOf(panel, "lblSigningResult", JLabel.class));
		assertFalse(onTheEventThread(() -> named(panel, "btnSign", JButton.class).isEnabled()));
		looked.countDown();
		awaitTheAnswer(panel);

		assertEquals("Not signed", textOf(panel, "lblSigningResult", JLabel.class));
		assertEquals("the process could not be started",
			textOf(panel, "txtSigningDetails", JTextArea.class));
	}

	/** The window with the file typed into it */
	private SignFilePanel panelFor(final OpenPgpSigner signer, final SigningQuestions questions)
		throws Exception
	{
		SignFilePanel panel = onTheEventThread(() -> new SignFilePanel(signer, questions));
		SwingUtilities.invokeAndWait(
			() -> named(panel, "txtFileToSign", JTextField.class).setText(file.toString()));
		return panel;
	}

	private static void await(final CountDownLatch latch) throws IOException
	{
		try
		{
			assertTrue(latch.await(TIMEOUT_SECONDS, TimeUnit.SECONDS), "the test looked in time");
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw new IOException("interrupted while the test looked", interrupted);
		}
	}

	/** Waits until the button is on again, which it is once the answer is shown */
	private static void awaitTheAnswer(final SignFilePanel panel) throws Exception
	{
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
		while (!onTheEventThread(() -> named(panel, "btnSign", JButton.class).isEnabled()))
		{
			assertTrue(System.nanoTime() < deadline,
				"no answer within " + TIMEOUT_SECONDS + " seconds");
			Thread.sleep(50);
		}
	}

	private static String textOf(final SignFilePanel panel, final String name,
		final Class<? extends JComponent> type) throws Exception
	{
		return onTheEventThread(() -> switch (named(panel, name, type))
		{
			case JLabel label -> label.getText();
			case JTextField field -> field.getText();
			case JTextArea area -> area.getText();
			case JComponent other -> throw new AssertionError("no text in " + other);
		});
	}

	private static <T> T onTheEventThread(final Supplier<T> supplier) throws Exception
	{
		AtomicReference<T> value = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> value.set(supplier.get()));
		return value.get();
	}
}
