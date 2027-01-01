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
package io.github.astrapi69.mystic.crypt.plugin.sharing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * "Shares needed" and "Shares produced" are Shamir's secret sharing threshold and total, and are
 * not self-explanatory from a two-word label alone - this panel had no tooltip on any field or
 * button at all
 */
class SecretSharingPanelBindingTest
{

	private static <T extends Component> T named(Container container, String name, Class<T> type)
	{
		for (Component component : container.getComponents())
		{
			if (type.isInstance(component) && name.equals(component.getName()))
			{
				return type.cast(component);
			}
			if (component instanceof Container child)
			{
				T found = named(child, name, type);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static void assertHasTooltip(JComponent component, String fieldName)
	{
		assertNotNull(component, fieldName + " must exist in the panel");
		String tooltip = component.getToolTipText();
		assertTrue(tooltip != null && !tooltip.isBlank(), fieldName + " must have a tooltip");
	}

	@Test
	void everyFieldExplainsItselfWithATooltip()
	{
		SecretSharingPanel panel = new SecretSharingPanel();

		assertHasTooltip(named(panel, "pwdSecret", JComponent.class), "secret");
		assertHasTooltip(named(panel, "txtSecretFile", JComponent.class), "secret file");
		assertHasTooltip(named(panel, "chkUseFile", JComponent.class), "use file");
		assertHasTooltip(named(panel, "spnThreshold", JComponent.class), "threshold");
		assertHasTooltip(named(panel, "spnTotalShares", JComponent.class), "total shares");
		assertHasTooltip(named(panel, "txtShares", JComponent.class), "shares");
		assertHasTooltip(named(panel, "txtRebuilt", JComponent.class), "rebuilt secret");
		assertHasTooltip(named(panel, "txtRebuiltFile", JComponent.class), "rebuilt file");
		assertHasTooltip(named(panel, "btnBrowseSecretFile", JComponent.class),
			"browse secret file");
		assertHasTooltip(named(panel, "btnSplit", JComponent.class), "split");
		assertHasTooltip(named(panel, "btnSaveShares", JComponent.class), "save shares");
		assertHasTooltip(named(panel, "btnCombine", JComponent.class), "combine");
		assertHasTooltip(named(panel, "btnLoadShares", JComponent.class), "load shares");
		assertHasTooltip(named(panel, "btnBrowseRebuiltFile", JComponent.class),
			"browse rebuilt file");
		assertHasTooltip(named(panel, "btnSaveRebuilt", JComponent.class), "save rebuilt secret");
	}

	/** A typed secret comes back from its shares as it was typed, whatever its characters are */
	@ParameterizedTest
	@ValueSource(strings = { "a secret", "Schl\u00fcssel \u20ac",
			"\u03bc\u03c5\u03c3\u03c4\u03b9\u03ba\u03cc \uD83D\uDD11" })
	void aTypedSecretComesBackFromItsShares(final String secret)
	{
		SecretSharingPanel panel = new SecretSharingPanel();
		named(panel, "pwdSecret", JTextComponent.class).setText(secret);

		named(panel, "btnSplit", AbstractButton.class).doClick();
		named(panel, "btnCombine", AbstractButton.class).doClick();

		assertEquals(secret, named(panel, "txtRebuilt", JTextComponent.class).getText(),
			panel.getResultText());
	}

	private static String permissionsOf(final File file) throws Exception
	{
		assumeTrue(file.toPath().getFileSystem().supportedFileAttributeViews().contains("posix"),
			"the file system knows no POSIX permissions");
		return PosixFilePermissions.toString(Files.getPosixFilePermissions(file.toPath()));
	}

	/**
	 * What the panel saves, the shares and the rebuilt secret, are files of their owner
	 */
	@Test
	void theSavedSharesAndTheRebuiltSecretAreFilesOfTheirOwner(@TempDir final File directory)
		throws Exception
	{
		SecretSharingPanel panel = new SecretSharingPanel();
		File secret = new File(directory, "secret.txt");
		File rebuilt = new File(directory, "rebuilt.txt");
		Files.writeString(secret.toPath(), "to be split");
		named(panel, "txtSecretFile", JTextComponent.class).setText(secret.getPath());
		named(panel, "chkUseFile", AbstractButton.class).setSelected(true);
		named(panel, "txtRebuiltFile", JTextComponent.class).setText(rebuilt.getPath());

		for (String button : List.of("btnSplit", "btnSaveShares", "btnCombine", "btnSaveRebuilt"))
		{
			named(panel, button, AbstractButton.class).doClick();
		}

		assertEquals("to be split", Files.readString(rebuilt.toPath()), panel.getResultText());
		assertEquals("rw-------", permissionsOf(rebuilt));
		assertEquals("rw-------", permissionsOf(new File(directory, "secret.txt.shares.txt")));
	}
}
