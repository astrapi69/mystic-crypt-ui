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
package io.github.astrapi69.mystic.crypt.ui.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Container;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import javax.swing.JDesktopPane;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.NeedsADisplay;

/**
 * {@link OwnedDialogs} gives a dialog the window of the component that asks for it (#63)
 */
@NeedsADisplay
class OwnedDialogsTest
{

	private static final int TIMEOUT_SECONDS = 20;

	private JFrame frame;

	/** A window on the desktop of the frame, and what is in it */
	private JInternalFrame toolWindow;

	private JPanel asker;

	/** The dialogs too: one that a test left open would hold the event dispatch thread */
	@AfterEach
	void disposeTheWindows() throws Exception
	{
		SwingUtilities
			.invokeAndWait(() -> Arrays.stream(Window.getWindows()).forEach(Window::dispose));
	}

	@Test
	@DisplayName("the owner is the window the component is shown in, the window itself, or none")
	void theOwner_isTheWindowOfTheCaller() throws Exception
	{
		JPanel inside = new JPanel();
		SwingUtilities.invokeAndWait(() -> {
			frame = new JFrame("caller");
			frame.add(inside);
			frame.pack();
		});

		assertSame(frame, OwnedDialogs.ownerOf(inside), "a component in a window");
		assertSame(frame, OwnedDialogs.ownerOf(frame), "a window");
		assertNull(OwnedDialogs.ownerOf(new JPanel()), "a component in no window yet");
		assertNull(OwnedDialogs.ownerOf(null), "no component");
	}

	@Test
	@DisplayName("the option dialog belongs to the caller's window, returns the option chosen and is disposed then")
	void theOptionDialog_belongsToTheCallersWindow() throws Exception
	{
		JPanel caller = new JPanel();
		SwingUtilities.invokeAndWait(() -> {
			frame = new JFrame("caller");
			frame.add(caller);
			frame.setBounds(100, 100, 400, 300);
			frame.setVisible(true);
		});
		AtomicInteger chosen = new AtomicInteger(Integer.MIN_VALUE);
		SwingUtilities.invokeLater(() -> chosen.set(OwnedDialogs.selectedOption(caller,
			new JPanel(), JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, "asked", null)));

		JDialog dialog = awaitDialog("asked");
		assertSame(frame, dialog.getOwner(), "the dialog belongs to the caller's window");
		SwingUtilities.invokeAndWait(() -> optionPaneOf(dialog).setValue(JOptionPane.OK_OPTION));
		SwingUtilities.invokeAndWait(() -> {
		});

		assertEquals(JOptionPane.OK_OPTION, chosen.get());
		boolean[] displayable = new boolean[1];
		SwingUtilities.invokeAndWait(() -> displayable[0] = dialog.isDisplayable());
		assertFalse(displayable[0], "the dialog is disposed once it is answered");
	}

	@Test
	@DisplayName("a question over a window on the desktop gives the value chosen and is disposed then")
	void theQuestion_givesTheValueChosen() throws Exception
	{
		openAToolWindow();
		JOptionPane pane = questionPane();
		FutureTask<Object> asking = asking(pane);
		JDialog dialog = awaitDialog("question");

		assertSame(frame, dialog.getOwner(), "the dialog belongs to the caller's window");
		SwingUtilities.invokeAndWait(() -> pane.setValue("open"));

		assertEquals("open", asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
		assertFalse(dialog.isDisplayable(), "the dialog is disposed once it is answered");
	}

	@Test
	@DisplayName("a question closes with the window that asks and gives nothing")
	void theQuestion_closesWithItsWindow() throws Exception
	{
		openAToolWindow();
		FutureTask<Object> asking = asking(questionPane());
		JDialog dialog = awaitDialog("question");

		SwingUtilities.invokeAndWait(toolWindow::dispose);

		SwingUtilities.invokeAndWait(
			() -> assertFalse(dialog.isShowing(), "the dialog is still open without its window"));
		assertNull(asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a window that is closed asks nothing")
	void theQuestion_isNotAskedByAClosedWindow() throws Exception
	{
		openAToolWindow();
		SwingUtilities.invokeAndWait(toolWindow::dispose);

		assertNull(asking(questionPane()).get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a message belongs to the caller's window, shows a name as it is written and is disposed then")
	void theMessage_showsANameAsItIsWritten() throws Exception
	{
		String name = "<html><b>bold</b>.txt";
		openAToolWindow();
		SwingUtilities.invokeLater(() -> OwnedDialogs.tell(asker, "not read:\n" + name, "told",
			JOptionPane.WARNING_MESSAGE));

		JDialog dialog = awaitDialog("told");
		JLabel line = labelIn(dialog, name);
		assertSame(frame, dialog.getOwner(), "the dialog belongs to the caller's window");
		assertNull(line.getClientProperty(BasicHTML.propertyKey), "the name was taken as markup");
		SwingUtilities.invokeAndWait(() -> optionPaneOf(dialog).setValue(JOptionPane.OK_OPTION));
		SwingUtilities.invokeAndWait(() -> assertFalse(dialog.isDisplayable()));
	}

	@ParameterizedTest(name = "{0} -> {1}")
	@CsvSource({ "replace, 0", "keep, 1" })
	@DisplayName("a question gives the index of the answer chosen")
	void theQuestionWithAnswers_givesTheIndexOfTheAnswerChosen(final String chosen,
		final int expected) throws Exception
	{
		FutureTask<Integer> asking = askingWhatToDo(new Object[] { "replace", "keep" });
		JDialog dialog = awaitDialog("asked");

		SwingUtilities.invokeAndWait(() -> optionPaneOf(dialog).setValue(chosen));

		assertEquals(expected, asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a question without answers of its own gives the option chosen")
	void theQuestionWithoutAnswers_givesTheOptionChosen() throws Exception
	{
		FutureTask<Integer> asking = askingWhatToDo(null);
		JDialog dialog = awaitDialog("asked");

		SwingUtilities.invokeAndWait(() -> optionPaneOf(dialog).setValue(JOptionPane.NO_OPTION));

		assertEquals(JOptionPane.NO_OPTION, asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	@Test
	@DisplayName("a question closed with its window button gives no answer")
	void theQuestionThatIsClosed_givesNoAnswer() throws Exception
	{
		FutureTask<Integer> asking = askingWhatToDo(new Object[] { "replace", "keep" });
		JDialog dialog = awaitDialog("asked");

		SwingUtilities.invokeAndWait(
			() -> dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING)));

		assertEquals(JOptionPane.CLOSED_OPTION, asking.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
	}

	private FutureTask<Integer> askingWhatToDo(final Object[] answers) throws Exception
	{
		openAToolWindow();
		FutureTask<Integer> asking = new FutureTask<>(
			() -> OwnedDialogs.ask(asker, "replace it?", "asked", JOptionPane.YES_NO_OPTION,
				JOptionPane.QUESTION_MESSAGE, answers, answers == null ? null : answers[1]));
		SwingUtilities.invokeLater(asking);
		return asking;
	}

	private static JLabel labelIn(final Container container, final String text) throws Exception
	{
		FutureTask<JLabel> found = new FutureTask<>(() -> labelsIn(container)
			.filter(label -> text.equals(label.getText())).findFirst().orElseThrow());
		SwingUtilities.invokeAndWait(found);
		return found.get();
	}

	private static Stream<JLabel> labelsIn(final Container container)
	{
		return Arrays.stream(container.getComponents())
			.flatMap(child -> child instanceof JLabel label
				? Stream.of(label)
				: child instanceof Container inner ? labelsIn(inner) : Stream.empty());
	}

	/** A window on a desktop, as a plugin's, which locking the workspace closes */
	private void openAToolWindow() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			asker = new JPanel();
			toolWindow = new JInternalFrame("tool", true, true);
			toolWindow.add(asker);
			toolWindow.setSize(200, 150);
			JDesktopPane desktop = new JDesktopPane();
			desktop.add(toolWindow);
			toolWindow.setVisible(true);
			frame = new JFrame("caller");
			frame.setContentPane(desktop);
			frame.setBounds(100, 100, 400, 300);
			frame.setVisible(true);
		});
	}

	private static JOptionPane questionPane()
	{
		return new JOptionPane("which?", JOptionPane.QUESTION_MESSAGE, JOptionPane.DEFAULT_OPTION,
			null, new Object[] { "open", "cancel" }, "open");
	}

	private FutureTask<Object> asking(final JOptionPane pane)
	{
		FutureTask<Object> asking = new FutureTask<>(
			() -> OwnedDialogs.answer(asker, pane, "question", pane));
		SwingUtilities.invokeLater(asking);
		return asking;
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
