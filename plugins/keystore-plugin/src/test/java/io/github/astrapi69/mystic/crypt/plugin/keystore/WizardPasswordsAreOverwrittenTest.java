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
package io.github.astrapi69.mystic.crypt.plugin.keystore;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.AbstractButton;
import javax.swing.JInternalFrame;
import javax.swing.SwingUtilities;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The two passwords typed into the "Create Key Store" wizard are overwritten once the wizard is
 * closed, whether it created the store or was cancelled
 */
class WizardPasswordsAreOverwrittenTest
{

	@TempDir
	Path directory;

	private final String password = "throwaway-" + UUID.randomUUID();

	private final List<String> openedTools = new ArrayList<>();

	private Dialog wizard;

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@BeforeEach
	void openTheWizard() throws Exception
	{
		KeyStoreMenuContribution contribution = new KeyStoreMenuContribution();
		contribution.connect(new HostWindow()
		{
			@Override
			public void openTool(String title, Component tool)
			{
				openedTools.add(title);
			}

			@Override
			public void open(JInternalFrame toolWindow)
			{
				throw new AssertionError("the wizard opens no window of its own");
			}

			@Override
			public Window getDialogOwner()
			{
				return null;
			}
		});
		SwingUtilities.invokeLater(() -> contribution.getMenuItems().get(1).doClick());
		wizard = awaitTheWizard();
	}

	@AfterEach
	void closeTheWizard() throws Exception
	{
		SwingUtilities.invokeAndWait(wizard::dispose);
	}

	private static Dialog awaitTheWizard() throws Exception
	{
		long deadline = System.currentTimeMillis() + 15_000;
		while (System.currentTimeMillis() < deadline)
		{
			for (Window window : Window.getWindows())
			{
				if (window.isShowing() && "dlgCreateKeyStoreWizard".equals(window.getName()))
				{
					return (Dialog)window;
				}
			}
			Thread.sleep(50);
		}
		throw new AssertionError("the wizard did not appear within 15 seconds");
	}

	private static <T> T onEventThread(Callable<T> task) throws Exception
	{
		FutureTask<T> future = new FutureTask<>(task);
		SwingUtilities.invokeAndWait(future);
		return future.get();
	}

	private <T extends Component> T named(Container root, String name, Class<T> type)
	{
		for (Component child : root.getComponents())
		{
			if (type.isInstance(child) && name.equals(child.getName()))
			{
				return type.cast(child);
			}
			if (child instanceof Container container)
			{
				T inside = named(container, name, type);
				if (inside != null)
				{
					return inside;
				}
			}
		}
		return null;
	}

	/** Types the password and gives the characters the wizard's model holds for it */
	private char[] typed(String field) throws Exception
	{
		return onEventThread(() -> {
			JMPasswordField passwordField = named(wizard, field, JMPasswordField.class);
			passwordField.setText(password);
			return passwordField.getPropertyModel().getObject();
		});
	}

	private void click(String text) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			AbstractButton button = withText(wizard, text);
			assertNotNull(button, "no button " + text);
			button.doClick();
		});
	}

	private static AbstractButton withText(Container root, String text)
	{
		for (Component child : root.getComponents())
		{
			if (child instanceof AbstractButton button && text.equals(button.getText()))
			{
				return button;
			}
			if (child instanceof Container container)
			{
				AbstractButton inside = withText(container, text);
				if (inside != null)
				{
					return inside;
				}
			}
		}
		return null;
	}

	/** Returns once the event that opened the wizard has run to its end */
	private static void assertOverwritten(char[]... entered) throws Exception
	{
		onEventThread(() -> null);
		for (char[] characters : entered)
		{
			assertArrayEquals(new char[characters.length], characters);
		}
	}

	@Test
	@DisplayName("after the store was created, which opens with the password that was typed")
	void afterTheStoreWasCreated() throws Exception
	{
		File store = directory.resolve("new.p12").toFile();
		onEventThread(() -> {
			named(wizard, "txtKeyStoreFile", JMTextField.class).setText(store.getAbsolutePath());
			return null;
		});
		char[] entered = typed("pwdStorePassword");
		char[] repeated = typed("pwdStorePasswordRepeated");
		assertEquals(password, String.valueOf(entered), "precondition: the wizard holds it");

		click("Finish");

		assertOverwritten(entered, repeated);
		assertEquals(List.of("Manage Key Store"), openedTools);
		assertEquals(0, KeyStore.getInstance(store, password.toCharArray()).size());
	}

	@Test
	@DisplayName("after the wizard was cancelled")
	void afterTheWizardWasCancelled() throws Exception
	{
		char[] entered = typed("pwdStorePassword");
		char[] repeated = typed("pwdStorePasswordRepeated");

		click("Cancel");

		assertOverwritten(entered, repeated);
		assertTrue(openedTools.isEmpty(), () -> "opened " + openedTools);
	}
}
