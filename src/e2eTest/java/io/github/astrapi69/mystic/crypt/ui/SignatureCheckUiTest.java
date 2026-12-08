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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPApi;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.SignatureParameters;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * End-to-end test of the OpenPGP signature check of the checksum plugin (#1257): a release, its
 * detached signature beside it and the public key of the signer, all made at run time, checked
 * through the window the Plugins menu opens; then the same signature over the release after it
 * changed. The key signs with a subkey, as a key gpg makes does.
 */
class SignatureCheckUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final String WINDOW = "Verify OpenPGP Signature";

	private static final String CHECKING = "checking the signature";

	private static final byte[] RELEASE = "the release, as it was signed\n"
		.getBytes(StandardCharsets.UTF_8);

	private static final OpenPGPApi OPEN_PGP = new BcOpenPGPApi();

	@Test
	@DisplayName("a release with its signature beside it checks out against the signer's key, a changed one does not")
	void aSignedReleaseChecksOutAndAChangedOneDoesNot() throws Exception
	{
		OpenPGPKey signer = OPEN_PGP
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(1, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addSigningSubkey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId("Release Manager <release@example.org>").build();
		File release = write("release.bin", RELEASE);
		File signature = write("release.bin.asc",
			signatureOf(signer).getBytes(StandardCharsets.UTF_8));
		File key = write("signer.asc",
			signer.toCertificate().toAsciiArmoredString().getBytes(StandardCharsets.UTF_8));
		String fingerprint = HexFormat.of().withUpperCase().formatHex(signer.getFingerprint());
		installPluginRequiringItBuilt(CHECKSUM_ZIP);
		File databaseFile = new File(tempHome, "signature-check.mcrdb");
		createDatabaseFileHeadless(databaseFile, MASTER_PASSWORD);
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		FrameFixture frame = application.showMainFrame();
		application.openPluginTool(WINDOW, WINDOW);

		GuiActionRunner.execute(() -> {
			frame.textBox("txtSignedFile").target().setText(release.getAbsolutePath());
			frame.textBox("txtKeyFile").target().setText(key.getAbsolutePath());
			frame.textBox("txtExpectedFingerprint").target()
				.setText(grouped(fingerprint).toLowerCase());
		});
		robot.waitForIdle();

		assertEquals("the signature is valid and made by the key with the expected fingerprint",
			verify(frame), "the fingerprint was typed as gpg shows it, in lower case");
		assertEquals(signature.getAbsolutePath(), text(frame, "txtSignatureFile"),
			"no signature was chosen, so the one beside the release was taken and named");
		String signerLines = text(frame, "txtSigner");
		assertTrue(signerLines.contains("Primary key: " + grouped(fingerprint)), signerLines);
		assertTrue(signerLines.contains("Signing subkey: "), signerLines);
		assertTrue(signerLines.contains("User ID: Release Manager <release@example.org>"),
			signerLines);

		Files.write(release.toPath(),
			"the release, changed afterwards\n".getBytes(StandardCharsets.UTF_8));

		String changed = verify(frame);
		assertTrue(changed.startsWith("the signature is NOT valid: "),
			"a release that changed after it was signed is not the signed one: " + changed);
	}

	/** Presses Verify and waits for the answer, which arrives after the click has returned */
	private String verify(final FrameFixture frame)
	{
		GuiActionRunner.execute(() -> frame.button("btnVerifySignature").target().doClick());
		Pause.pause(new Condition("the signature check has answered")
		{
			@Override
			public boolean test()
			{
				String result = result(frame);
				return !result.isBlank() && !CHECKING.equals(result);
			}
		}, 30000);
		return result(frame);
	}

	private String result(final FrameFixture frame)
	{
		return GuiActionRunner.execute(() -> frame.label("lblSignatureResult").target().getText());
	}

	private String text(final FrameFixture frame, final String name)
	{
		return GuiActionRunner.execute(() -> frame.textBox(name).target().getText());
	}

	private File write(final String name, final byte[] content) throws IOException
	{
		return Files.write(new File(tempHome, name).toPath(), content).toFile();
	}

	/** A detached signature of the release, made with the key's signing subkey */
	private static String signatureOf(final OpenPGPKey key) throws PGPException, IOException
	{
		List<OpenPGPComponentKey> signingKeys = key.getSigningKeys();
		OpenPGPComponentKey signingKey = signingKeys.get(signingKeys.size() - 1);
		return OPEN_PGP.createDetachedSignature().addSigningKey(key.getSecretKey(signingKey),
			(char[])null, new SignatureParameters.Callback()
			{
				@Override
				public SignatureParameters apply(final SignatureParameters parameters)
				{
					return parameters;
				}
			}).sign(new ByteArrayInputStream(RELEASE)).get(0).toAsciiArmoredString();
	}

	/** The fingerprint in groups of four digits, as gpg and the window show it */
	private static String grouped(final String fingerprint)
	{
		return fingerprint.replaceAll("(.{4})(?!$)", "$1 ");
	}
}
