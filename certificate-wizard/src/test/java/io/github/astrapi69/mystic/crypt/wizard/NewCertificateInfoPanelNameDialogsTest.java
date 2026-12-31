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
package io.github.astrapi69.mystic.crypt.wizard;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Window;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.condition.DisabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import io.github.astrapi69.mystic.crypt.wizard.model.CertificateInfoModel;
import io.github.astrapi69.mystic.crypt.wizard.model.DistinguishedNameInfoModel;

/**
 * The two dialogs of {@link NewCertificateInfoPanel} that ask for a name field by field, the
 * issuer's and the subject's: what they are given reaches the panel, and what they are not given
 * changes nothing, however they are closed
 */
@DisabledIf(value = "java.awt.GraphicsEnvironment#isHeadless", disabledReason = "needs a display, and this JVM is headless")
class NewCertificateInfoPanelNameDialogsTest
{

	private static final int TIMEOUT_SECONDS = 20;

	private JFrame frame;

	private NewCertificateInfoPanel panel;

	/** The two names a certificate has, each with its button, its dialog and where it is kept */
	enum Name
	{
		ISSUER("Create issuer", NewCertificateInfoPanel::getBtnCreateIssuer,
			CertificateInfoModel::getIssuer), SUBJECT("Create subject",
				NewCertificateInfoPanel::getBtnCreateSubject, CertificateInfoModel::getSubject);

		private final String dialogTitle;

		private final Function<NewCertificateInfoPanel, JButton> button;

		private final Function<CertificateInfoModel, DistinguishedNameInfoModel> kept;

		Name(final String dialogTitle, final Function<NewCertificateInfoPanel, JButton> button,
			final Function<CertificateInfoModel, DistinguishedNameInfoModel> kept)
		{
			this.dialogTitle = dialogTitle;
			this.button = button;
			this.kept = kept;
		}
	}

	/** The dialogs too: one that a test left open would hold the event dispatch thread */
	@AfterEach
	void disposeTheWindows() throws Exception
	{
		SwingUtilities
			.invokeAndWait(() -> Arrays.stream(Window.getWindows()).forEach(Window::dispose));
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Name.class)
	@DisplayName("a dialog closed with its window button changes nothing and ends without an error")
	void theDialog_changesNothing_whenItsWindowIsClosed(final Name name) throws Exception
	{
		FutureTask<Void> click = clickOn(name);
		JDialog dialog = awaitDialog(name.dialogTitle);

		SwingUtilities.invokeAndWait(
			() -> dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING)));

		click.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		assertNothingKept(name);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Name.class)
	@DisplayName("a dialog that is cancelled changes nothing")
	void theDialog_changesNothing_whenItIsCancelled(final Name name) throws Exception
	{
		FutureTask<Void> click = clickOn(name);
		JDialog dialog = awaitDialog(name.dialogTitle);

		SwingUtilities
			.invokeAndWait(() -> optionPaneOf(dialog).setValue(JOptionPane.CANCEL_OPTION));

		click.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		assertNothingKept(name);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Name.class)
	@DisplayName("the name a confirmed dialog holds is in the field and in the model")
	void theName_isInTheFieldAndTheModel_whenTheDialogIsConfirmed(final Name name) throws Exception
	{
		FutureTask<Void> click = clickOn(name);
		JDialog dialog = awaitDialog(name.dialogTitle);

		SwingUtilities.invokeAndWait(() -> {
			JOptionPane pane = optionPaneOf(dialog);
			((NewCertificateAttributesPanel)pane.getMessage()).getTxtCommonName()
				.setText("typed in the dialog");
			pane.setValue(JOptionPane.OK_OPTION);
		});

		click.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		assertEquals("typed in the dialog", keptBy(name).getCommonName(), "in the model");
		assertEquals(DistinguishedNameInfoModel.toDistinguishedNameInfo(keptBy(name))
			.toRepresentableString(), fieldOf(name), "in the field");
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Name.class)
	@DisplayName("the dialog belongs to the window the panel is shown in and closes with it")
	void theDialog_belongsToTheWindowThatAsks(final Name name) throws Exception
	{
		FutureTask<Void> click = clickOn(name);
		JDialog dialog = awaitDialog(name.dialogTitle);

		assertSame(frame, dialog.getOwner(), "the window the panel is shown in");
		SwingUtilities.invokeAndWait(frame::dispose);

		click.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		assertFalse(dialog.isShowing(), "the dialog is still open without its window");
		assertNothingKept(name);
	}

	private void assertNothingKept(final Name name)
	{
		assertAll(() -> assertEquals("", fieldOf(name), "the field"),
			() -> assertNull(keptBy(name), "the model"));
	}

	private String fieldOf(final Name name)
	{
		return (name == Name.ISSUER ? panel.getTxtIssuer() : panel.getTxtSubject()).getText();
	}

	private DistinguishedNameInfoModel keptBy(final Name name)
	{
		return name.kept.apply(panel.getModelObject());
	}

	/** Shows the panel in a window and presses the button; the task ends when the dialog is gone */
	private FutureTask<Void> clickOn(final Name name) throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel = new NewCertificateInfoPanel();
			frame = new JFrame("asks for the names");
			frame.add(panel);
			frame.pack();
			frame.setVisible(true);
		});
		FutureTask<Void> click = new FutureTask<>(() -> name.button.apply(panel).doClick(), null);
		SwingUtilities.invokeLater(click);
		return click;
	}

	private static JDialog awaitDialog(final String title) throws Exception
	{
		for (int attempt = 0; attempt < 100; attempt++)
		{
			JDialog[] found = new JDialog[1];
			SwingUtilities.invokeAndWait(() -> found[0] = Arrays.stream(Window.getWindows())
				.filter(JDialog.class::isInstance).map(JDialog.class::cast)
				.filter(dialog -> title.equals(dialog.getTitle()) && dialog.isShowing()).findFirst()
				.orElse(null));
			if (found[0] != null)
			{
				return found[0];
			}
			Thread.sleep(50);
		}
		throw new AssertionError("no dialog '" + title + "' opened");
	}

	/** JOptionPane.createDialog puts the pane into the dialog's content pane, alone */
	private static JOptionPane optionPaneOf(final JDialog dialog)
	{
		return (JOptionPane)dialog.getContentPane().getComponent(0);
	}
}
