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
package io.github.astrapi69.mystic.crypt.plugin.keygen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.security.PublicKey;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JComboBox;
import javax.swing.JComponent;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.api.key.KeyFormat;
import io.github.astrapi69.crypt.api.key.KeySize;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * Tests that the components of {@link GenerateKeysPanel} are bound to the
 * {@link GenerateKeysModelBean} the panel holds: the algorithm, the curve and the key file format
 * that were chosen are what the buttons work with, and the boxes offer exactly the values the tool
 * supports, in the order it offers them.
 * <p>
 * The proof is the key that comes out and the file that appears, not a setter that was called.
 */
@DisplayName("The key generation tool window reads what it generates and saves from its model")
class GenerateKeysPanelBindingTest
{

	/** The curve chosen in the test, one that is not the first the box offers */
	private static final String CHOSEN_CURVE = "secp256k1";

	@TempDir
	File temporaryDirectory;

	@TempDir
	File configurationDirectory;

	@BeforeAll
	static void registerBouncyCastle()
	{
		// self-contained on purpose: the application registers the provider at startup, but a test
		// must never depend on another class having run first
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@BeforeEach
	void useATemporaryConfigurationDirectory()
	{
		// the panel preselects the algorithm from the installed configuration directory; a
		// temporary one keeps the test off the real settings of this machine
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			configurationDirectory.getAbsolutePath());
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	private static List<Object> itemsOf(final JComboBox<?> comboBox)
	{
		List<Object> items = new ArrayList<>();
		for (int index = 0; index < comboBox.getItemCount(); index++)
		{
			items.add(comboBox.getItemAt(index));
		}
		return items;
	}

	@Test
	@DisplayName("a stored default the window does not offer opens it on RSA, an entry its list has (#894)")
	void aStoredDefaultTheWindowDoesNotOfferOpensItOnRsa() throws Exception
	{
		PluginSettingsStore.save(configurationDirectory, KeygenSettingsContribution.PLUGIN_ID,
			new KeygenSettingsContribution().getDefaults(),
			Map.of(KeygenSettingsContribution.KEY_ALGORITHM, KeyPairGeneratorAlgorithm.DH.name()));

		GenerateKeysPanel panel = new GenerateKeysPanel();

		Object selected = panel.getCmbAlgorithm().getSelectedItem();
		assertEquals(KeyPairGeneratorAlgorithm.RSA, selected,
			"a stored DH opened the window on DH, which its dropdown does not list");
		assertEquals(KeygenSupport.OFFERED_ALGORITHMS, itemsOf(panel.getCmbAlgorithm()),
			"and the dropdown lists the six it offers, nothing that came in with the setting");
	}

	@Test
	@DisplayName("generating uses the algorithm and the curve chosen in the bound boxes")
	void generateUsesTheAlgorithmAndTheCurveFromTheBoundBoxes()
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();

		panel.getCmbAlgorithm().setSelectedItem(KeyPairGeneratorAlgorithm.EC);
		panel.getCmbCurve().setSelectedItem(CHOSEN_CURVE);
		panel.getCryptographyPanel().getBtnGenerate().doClick();

		PublicKey publicKey = panel.getModelObject().getPublicKey();
		assertEquals("EC", publicKey.getAlgorithm(),
			"the algorithm of the bound box did not reach the generation");
		assertEquals(CHOSEN_CURVE, KeygenSupport.curveOf(publicKey),
			"the key must sit on the curve that was picked, not on the provider's default");
	}

	@ParameterizedTest(name = "a private key saved as {0} begins with {1}")
	@DisplayName("the key file format chosen in the bound box decides what is written")
	@CsvSource({ "PKCS_8, -----BEGIN PRIVATE KEY-----", "PKCS_1, -----BEGIN RSA PRIVATE KEY-----" })
	void theKeyFileFormatFromTheBoundBoxDecidesWhatIsWritten(final KeyFormat keyFormat,
		final String header) throws Exception
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();
		panel.getCryptographyPanel().getCmbKeySize().setSelectedItem(KeySize.KEYSIZE_1024);
		panel.getCmbKeyFormat().setSelectedItem(keyFormat);
		panel.getCryptographyPanel().getBtnGenerate().doClick();

		File privateKeyFile = new File(temporaryDirectory, "private-" + keyFormat + ".pem");
		panel.savePrivateKeyTo(privateKeyFile);

		String pem = Files.readString(privateKeyFile.toPath());
		assertTrue(pem.startsWith(header), "the format of the bound box did not reach the file: "
			+ pem.lines().findFirst().orElse(""));
	}

	@Test
	@DisplayName("clearing puts the configured algorithm back into the model")
	void clearPutsTheConfiguredAlgorithmBackIntoTheModel()
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();

		panel.getCmbAlgorithm().setSelectedItem(KeyPairGeneratorAlgorithm.ML_DSA_65);
		assertEquals(KeyPairGeneratorAlgorithm.ML_DSA_65, panel.getModelObject().getAlgorithm(),
			"what was chosen in the box has to be in the model");
		assertFalse(panel.getCryptographyPanel().getCmbKeySize().isEnabled(),
			"a modern algorithm has a fixed parameter set, so the key size is irrelevant");

		panel.getCryptographyPanel().getBtnClear().doClick();

		assertEquals(KeyPairGeneratorAlgorithm.RSA, panel.getModelObject().getAlgorithm(),
			"clearing has to put the configured algorithm back into the model");
		assertEquals(KeySize.KEYSIZE_2048, panel.getModelObject().getKeySize());
		assertTrue(panel.getCryptographyPanel().getCmbKeySize().isEnabled());
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = KeySize.class, mode = EnumSource.Mode.EXCLUDE, names = "UNKNOWN")
	@DisplayName("clearing puts the configured key size back, whichever it is")
	void clearPutsTheConfiguredKeySizeBack(final KeySize configured) throws Exception
	{
		store(KeygenSettingsContribution.KEY_KEY_SIZE, configured.name());
		GenerateKeysPanel panel = new GenerateKeysPanel();
		KeySize other = configured == KeySize.KEYSIZE_4096
			? KeySize.KEYSIZE_8192
			: KeySize.KEYSIZE_4096;
		panel.getCryptographyPanel().getCmbKeySize().setSelectedItem(other);

		panel.getCryptographyPanel().getBtnClear().doClick();

		assertEquals(configured, panel.getCryptographyPanel().getCmbKeySize().getSelectedItem());
		assertEquals(configured, panel.getModelObject().getKeySize());
	}

	@ParameterizedTest(name = "{0}: key size {1}, key format {2}")
	@CsvSource({ "RSA, true, true", "EC, false, true", "X25519, false, false",
			"ML_DSA_65, false, false" })
	@DisplayName("a new window and a cleared one offer only what the configured algorithm takes")
	void aNewWindowAndAClearedOneOfferWhatTheConfiguredAlgorithmTakes(final String configured,
		final boolean keySizeOffered, final boolean keyFormatOffered) throws Exception
	{
		store(KeygenSettingsContribution.KEY_ALGORITHM, configured);

		GenerateKeysPanel panel = new GenerateKeysPanel();

		assertEquals(keySizeOffered, panel.getCryptographyPanel().getCmbKeySize().isEnabled(),
			"the key size box of a new window");
		assertEquals(keyFormatOffered, panel.getCmbKeyFormat().isEnabled(),
			"the key format box of a new window");

		panel.getCmbAlgorithm().setSelectedItem(KeyPairGeneratorAlgorithm.RSA);
		panel.getCryptographyPanel().getBtnClear().doClick();

		assertEquals(keySizeOffered, panel.getCryptographyPanel().getCmbKeySize().isEnabled(),
			"the key size box after Clear");
		assertEquals(keyFormatOffered, panel.getCmbKeyFormat().isEnabled(),
			"the key format box after Clear");
	}

	private void store(final String key, final String setting) throws Exception
	{
		KeygenSettingsContribution contribution = new KeygenSettingsContribution();
		PluginSettingsStore.save(configurationDirectory, contribution.getPluginId(),
			contribution.getDefaults(), Map.of(key, setting));
	}

	@Test
	@DisplayName("the boxes offer the supported values in the order the tool offers them")
	void theBoxesOfferTheSupportedValuesInTheOfferedOrder()
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();

		assertEquals(KeygenSupport.CURVES, itemsOf(panel.getCmbCurve()));
		assertEquals(KeygenSupport.keyFormats(), itemsOf(panel.getCmbKeyFormat()));
		assertEquals(KeygenSupport.CURVES.get(0), panel.getModelObject().getCurve(),
			"the curve the box starts on has to be in the model");
		assertEquals(KeygenSupport.keyFormats().get(0), panel.getModelObject().getKeyFormat(),
			"the key file format the box starts on has to be in the model");
	}

	private static void assertHasTooltip(JComponent component, String fieldName)
	{
		String tooltip = component.getToolTipText();
		assertTrue(tooltip != null && !tooltip.isBlank(), fieldName + " must have a tooltip");
	}

	@Test
	@DisplayName("the algorithm, curve, key format and save format boxes all explain themselves")
	void everyBoxExplainsItselfWithATooltip()
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();

		assertHasTooltip(panel.getCmbAlgorithm(), "algorithm");
		assertHasTooltip(panel.getCmbCurve(), "curve");
		assertHasTooltip(panel.getCmbKeyFormat(), "key format");
		assertHasTooltip(panel.getCmbSaveFormat(), "save format");
	}

	/**
	 * "Save certificate..." used to enable for RSA only, though the underlying certificate builder
	 * ({@code CertificateInfoModelToX509.defaultSignatureAlgorithmFor}) already signs with EC just
	 * as well - RSA and EC are the only two of the six offered algorithms that can sign a
	 * certificate at all, the rest are pure key agreement (X25519, X448), a pure KEM (ML-KEM-768)
	 * or a post-quantum signature this certificate builder does not support (ML-DSA-65) (#189)
	 */
	@ParameterizedTest(name = "{0} can create a certificate: {1}")
	@CsvSource({ "RSA, true", "EC, true", "X25519, false", "X448, false", "ML_KEM_768, false",
			"ML_DSA_65, false" })
	@DisplayName("save certificate enables for exactly the algorithms that can sign one")
	void saveCertificateEnablesForExactlyTheAlgorithmsThatCanSignOne(String algorithmName,
		boolean canCertify)
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();
		KeyPairGeneratorAlgorithm algorithm = KeyPairGeneratorAlgorithm.valueOf(algorithmName);
		panel.getCmbAlgorithm().setSelectedItem(algorithm);
		if (KeyPairGeneratorAlgorithm.EC.equals(algorithm))
		{
			panel.getCmbCurve().setSelectedItem(CHOSEN_CURVE);
		}

		panel.getCryptographyPanel().getBtnGenerate().doClick();

		assertEquals(canCertify, panel.getCryptographyPanel().getBtnSaveCertificate().isEnabled());
		assertEquals(canCertify,
			panel.getCryptographyPanel().getLblCertificateReason().getText().isBlank(),
			"an algorithm that cannot certify must say why, visibly, not only on hover");
	}

	@Test
	@DisplayName("clearing puts the certificate button out of reach again, with a visible reason")
	void clearingPutsTheCertificateButtonOutOfReachWithAVisibleReason()
	{
		GenerateKeysPanel panel = new GenerateKeysPanel();
		panel.getCmbAlgorithm().setSelectedItem(KeyPairGeneratorAlgorithm.RSA);
		panel.getCryptographyPanel().getCmbKeySize().setSelectedItem(KeySize.KEYSIZE_1024);
		panel.getCryptographyPanel().getBtnGenerate().doClick();

		panel.getCryptographyPanel().getBtnClear().doClick();

		assertFalse(panel.getCryptographyPanel().getBtnSaveCertificate().isEnabled());
		assertFalse(panel.getCryptographyPanel().getLblCertificateReason().getText().isBlank());
	}
}
