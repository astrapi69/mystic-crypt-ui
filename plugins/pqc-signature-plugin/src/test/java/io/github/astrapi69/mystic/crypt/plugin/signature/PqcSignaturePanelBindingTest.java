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
package io.github.astrapi69.mystic.crypt.plugin.signature;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Security;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.text.JTextComponent;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.writer.PrivateKeyWriter;
import io.github.astrapi69.crypt.data.key.writer.PublicKeyWriter;
import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginSettingsStore;

/**
 * Tests that the panel really works off its {@link PqcSignaturePanelModel}: what is typed into a
 * component has to reach the model, because every action reads the model and no longer the widget.
 * The panel is driven the way the end-to-end tests drive it - components looked up by their name,
 * buttons clicked - but headlessly, without a frame.
 */
class PqcSignaturePanelBindingTest
{

	@TempDir
	File workingDirectory;

	private PqcSignaturePanel panel;

	@BeforeEach
	void createThePanelWithATemporaryConfigurationDirectory()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
		// the panel starts with the configured algorithm and message; a temporary configuration
		// directory keeps the test off the real settings of this machine
		System.setProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY,
			workingDirectory.getAbsolutePath());
		panel = new PqcSignaturePanel();
	}

	@AfterEach
	void restoreTheConfigurationDirectory()
	{
		System.clearProperty(PluginSettingsStore.CONFIGURATION_DIRECTORY_PROPERTY);
	}

	/**
	 * The key files, the file to sign and the checkbox all reach the model: signing and verifying
	 * work with nothing but what was typed into the components
	 */
	@Test
	void signsAndVerifiesWithWhatWasTypedIntoTheComponents() throws Exception
	{
		KeyPair keyPair = KeyPairFactory.newKeyPair("RSA");
		File privateKeyFile = new File(workingDirectory, "signing-key.pem");
		File publicKeyFile = new File(workingDirectory, "signing-key-public.pem");
		PrivateKeyWriter.writeInPemFormat(keyPair.getPrivate(), privateKeyFile);
		PublicKeyWriter.writeInPemFormat(keyPair.getPublic(), publicKeyFile);
		File documentFile = new File(workingDirectory, "contract.txt");
		Files.writeString(documentFile.toPath(), "this is the document that gets signed");

		type("txtPrivateKeyFile", privateKeyFile.getAbsolutePath());
		type("txtPublicKeyFile", publicKeyFile.getAbsolutePath());
		type("txtDataFile", documentFile.getAbsolutePath());
		checkBox("chkUseFile").setSelected(true);

		click("btnSign");
		assertTrue(panel.getResultText().contains("SHA256withRSA"),
			"the algorithm has to come from the key file that was typed in: "
				+ panel.getResultText());

		click("btnVerify");
		assertEquals("signature is valid", panel.getResultText());
	}

	/** The message field reaches the model: what is signed is the text that stands in it */
	@Test
	void signsTheMessageThatStandsInTheMessageField()
	{
		click("btnGenerate");
		type("txtMessage", "the message that is signed");

		click("btnSign");
		click("btnVerify");
		assertEquals("signature is valid", panel.getResultText());

		type("txtMessage", "a different message");
		click("btnVerify");
		assertEquals("signature is not valid", panel.getResultText(),
			"a changed message must not verify with the old signature");
	}

	/** The algorithm combo box reaches the model: the key pair is generated for the chosen one */
	@ParameterizedTest
	@ValueSource(strings = { "ML-DSA-44", "Ed25519" })
	void generatesAKeyPairForTheAlgorithmChosenInTheComboBox(String algorithm)
	{
		comboBox().setSelectedItem(algorithm);

		click("btnGenerate");

		assertTrue(panel.getResultText().contains(algorithm),
			"the chosen algorithm has to reach the model: " + panel.getResultText());
	}

	/** The signature file field reaches the model, and a loaded signature reaches it back */
	@Test
	void savesAndLoadsTheSignatureThroughTheFileField()
	{
		File signatureFile = new File(workingDirectory, "message.sig");
		click("btnGenerate");
		type("txtMessage", "the message that is signed");
		click("btnSign");

		type("txtSignatureFile", signatureFile.getAbsolutePath());
		click("btnSaveSignature");
		assertTrue(signatureFile.exists(), "saving must write the file: " + panel.getResultText());

		type("txtSignature", "");
		click("btnVerify");
		assertEquals("there is no signature to check", panel.getResultText(),
			"an emptied signature field has to empty the model too");

		click("btnLoadSignature");
		click("btnVerify");
		assertEquals("signature is valid", panel.getResultText());
	}

	/** A file that is there is replaced by the signature only when the user says so (#300) */
	@ParameterizedTest(name = "answered with yes: {0}")
	@ValueSource(booleans = { false, true })
	void savingReplacesAnExistingFileOnlyWhenTheUserSaysSo(boolean yes) throws Exception
	{
		File existing = new File(workingDirectory, "contract.sig");
		byte[] whatWasThere = "the signature of another day".getBytes(StandardCharsets.UTF_8);
		Files.write(existing.toPath(), whatWasThere);
		List<Object> asked = new ArrayList<>();
		panel = new PqcSignaturePanel()
		{
			private static final long serialVersionUID = 1L;

			@Override
			boolean mayReplace(final File target, final DataClass dataClass)
			{
				asked.addAll(List.of(target, dataClass));
				return yes;
			}
		};
		click("btnGenerate");
		type("txtMessage", "the message that is signed");
		click("btnSign");
		byte[] signature = Base64.getDecoder()
			.decode(component(JTextComponent.class, "txtSignature").getText());
		type("txtSignatureFile", existing.getAbsolutePath());

		click("btnSaveSignature");

		assertArrayEquals(yes ? signature : whatWasThere, Files.readAllBytes(existing.toPath()),
			panel.getResultText());
		assertEquals(List.of(existing.getAbsoluteFile(), DataClass.DERIVED), asked);
	}

	/**
	 * A check that could not run is not a verdict: "signature is not valid" is what a forged
	 * signature is answered with, so a key or a file that cannot be read has to be named instead
	 */
	@ParameterizedTest(name = "{0}")
	@EnumSource(CheckThatCannotRun.class)
	void aCheckThatCannotRun_saysWhy_andGivesNoVerdict(CheckThatCannotRun obstacle) throws Exception
	{
		type("txtSignature", Base64.getEncoder().encodeToString(new byte[64]));
		obstacle.prepare(this);

		click("btnVerify");

		assertEquals("not checked: " + obstacle.reason(workingDirectory), panel.getResultText());
	}

	/** What keeps the signature of a check from being looked at, and what the window says to it */
	private enum CheckThatCannotRun
	{
		NO_KEY_CHOSEN_AND_NONE_GENERATED {
			@Override
			void prepare(PqcSignaturePanelBindingTest test)
			{
				test.type("txtPublicKeyFile", "");
			}

			@Override
			String reason(File directory)
			{
				return "choose a public key or certificate file, or generate a key pair first";
			}
		},
		THE_KEY_FILE_DOES_NOT_EXIST {
			@Override
			void prepare(PqcSignaturePanelBindingTest test)
			{
				test.type("txtPublicKeyFile", fileIn(test.workingDirectory).getAbsolutePath());
			}

			@Override
			String reason(File directory)
			{
				return "'" + fileIn(directory) + "' is not a file that could be read";
			}
		},
		THE_KEY_CANNOT_CHECK_SIGNATURES {
			@Override
			void prepare(PqcSignaturePanelBindingTest test) throws Exception
			{
				File publicKeyFile = new File(test.workingDirectory, "agreement.pem");
				PublicKeyWriter.writeInPemFormat(
					KeyPairGenerator.getInstance("X25519").generateKeyPair().getPublic(),
					publicKeyFile);
				test.type("txtPublicKeyFile", publicKeyFile.getAbsolutePath());
			}

			@Override
			String reason(File directory)
			{
				return "'X25519' is not a signature algorithm this tool knows";
			}
		},
		THE_SIGNED_FILE_DOES_NOT_EXIST {
			@Override
			void prepare(PqcSignaturePanelBindingTest test)
			{
				test.click("btnGenerate");
				test.type("txtSignature", Base64.getEncoder().encodeToString(new byte[64]));
				test.type("txtDataFile", fileIn(test.workingDirectory).getAbsolutePath());
				test.checkBox("chkUseFile").setSelected(true);
			}

			@Override
			String reason(File directory)
			{
				return "'" + fileIn(directory) + "' is not a file that could be read";
			}
		};

		abstract void prepare(PqcSignaturePanelBindingTest test) throws Exception;

		abstract String reason(File directory);

		private static File fileIn(File directory)
		{
			return new File(directory, "nothing-is-here");
		}
	}

	/** A key file that holds no key is no verdict either; what the reader says about it varies */
	@Test
	void aKeyFileWithoutAKey_givesNoVerdict() throws Exception
	{
		File noKey = new File(workingDirectory, "no-key.pem");
		Files.writeString(noKey.toPath(), "this is not a key");
		type("txtSignature", Base64.getEncoder().encodeToString(new byte[64]));
		type("txtPublicKeyFile", noKey.getAbsolutePath());

		click("btnVerify");

		assertTrue(panel.getResultText().startsWith("not checked: "), panel.getResultText());
	}

	/** A signature of the wrong length makes some verifiers throw, and it is a wrong signature */
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "Ed25519", "ML-DSA-44", "SLH-DSA-SHA2-128F" })
	void aSignatureOfTheWrongLength_isNotValid(String algorithm)
	{
		comboBox().setSelectedItem(algorithm);
		click("btnGenerate");
		type("txtSignature", Base64.getEncoder().encodeToString(new byte[10]));

		click("btnVerify");

		assertEquals("signature is not valid", panel.getResultText());
	}

	/** The same for a classical key, which comes from a file */
	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "RSA", "EC" })
	void aSignatureOfTheWrongLength_isNotValid_whenTheKeyIsClassical(String algorithm)
		throws Exception
	{
		File publicKeyFile = new File(workingDirectory, "classical.pem");
		PublicKeyWriter.writeInPemFormat(
			KeyPairGenerator.getInstance(algorithm).generateKeyPair().getPublic(), publicKeyFile);
		type("txtPublicKeyFile", publicKeyFile.getAbsolutePath());
		type("txtSignature", Base64.getEncoder().encodeToString(new byte[10]));

		click("btnVerify");

		assertEquals("signature is not valid", panel.getResultText());
	}

	/** Without a key file and without a generated pair there is nothing to sign with */
	@Test
	void withoutAKeyThereIsNothingToSignWith()
	{
		click("btnSign");

		assertTrue(panel.getResultText().contains("generate a key pair first"),
			panel.getResultText());
		assertFalse(panel.getResultText().contains("signed 0 bytes"));
	}

	private void type(String name, String text)
	{
		component(JTextComponent.class, name).setText(text);
	}

	private void click(String name)
	{
		component(JButton.class, name).doClick();
	}

	private JCheckBox checkBox(String name)
	{
		return component(JCheckBox.class, name);
	}

	private JComboBox<?> comboBox()
	{
		return component(JComboBox.class, "cmbAlgorithm");
	}

	private <T extends Component> T component(Class<T> type, String name)
	{
		T found = find(panel, type, name);
		if (found == null)
		{
			throw new AssertionError("no " + type.getSimpleName() + " named '" + name + "'");
		}
		return found;
	}

	private <T extends Component> T find(Container container, Class<T> type, String name)
	{
		for (Component component : container.getComponents())
		{
			if (type.isInstance(component) && name.equals(component.getName()))
			{
				return type.cast(component);
			}
			if (component instanceof Container)
			{
				T found = find((Container)component, type, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static void assertHasTooltip(javax.swing.JComponent component, String fieldName)
	{
		String tooltip = component.getToolTipText();
		assertTrue(tooltip != null && !tooltip.isBlank(), fieldName + " must have a tooltip");
	}

	@Test
	void everyFieldExplainsItselfWithATooltip()
	{
		assertHasTooltip(component(javax.swing.JComponent.class, "cmbAlgorithm"), "algorithm");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtMessage"), "message");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtDataFile"), "data file");
		assertHasTooltip(component(javax.swing.JComponent.class, "chkUseFile"), "use file");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtPrivateKeyFile"),
			"private key file");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtPublicKeyFile"),
			"public key file");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtSignatureFile"),
			"signature file");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtPublicKey"), "public key");
		assertHasTooltip(component(javax.swing.JComponent.class, "txtSignature"), "signature");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnGenerate"), "generate");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnBrowsePrivateKey"),
			"browse private key");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnBrowsePublicKey"),
			"browse public key");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnBrowseDataFile"),
			"browse data file");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnBrowseSignatureFile"),
			"browse signature file");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnSign"), "sign");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnVerify"), "verify");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnSaveSignature"),
			"save signature");
		assertHasTooltip(component(javax.swing.JComponent.class, "btnLoadSignature"),
			"load signature");
	}
}
