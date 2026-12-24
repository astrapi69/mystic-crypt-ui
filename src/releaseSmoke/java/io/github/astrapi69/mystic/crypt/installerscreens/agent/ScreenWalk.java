/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.installerscreens.agent;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Walks the installer's pages and takes a screenshot of each, in the installer's JVM.
 *
 * <p>
 * The components are found by the names IzPack 5.2.7 gives them
 * ({@code com.izforge.izpack.api.GuiId}: {@code nextButton}, {@code quitButton},
 * {@code dialogPicker}, {@code okButtonLang}, {@code LicenceYesRadio},
 * {@code pathSelectionPanelPathTextField}) and the pages by the class of the {@code IzPanel} that
 * is showing. What was captured goes, one file name per line, into {@value #REPORT}; a failure goes
 * there as a line {@value #FAILED} and ends the installer's JVM, so the test fails at once and not
 * after its timeout.
 */
final class ScreenWalk
{

	static final String REPORT = "pages.txt";
	static final String FAILED = "FAILED ";

	private static final String LANGUAGE_DIALOG = "LanguageDialog";
	private static final String CREATE_DIRECTORY_DIALOG = "TargetPanel-createdir";
	private static final String TARGET_PANEL = "TargetPanel";
	private static final String LICENCE_PANEL = "LicencePanel";
	private static final String INSTALL_PANEL = "InstallPanel";
	private static final String FINISH_PANEL = "FinishPanel";
	private static final String IZ_PANEL = "com.izforge.izpack.installer.gui.IzPanel";
	private static final String INSTALLER_FRAME = "com.izforge.izpack.installer.gui.InstallerFrame";
	private static final long PAGE_SECONDS = 90;
	private static final long INSTALL_SECONDS = 15 * 60;
	private static final long SETTLE_MILLISECONDS = 1200;
	private static final long POLL_MILLISECONDS = 100;

	private final List<String> plan;
	private final Path out;
	private final String target;
	private final ScreenLanguage language;

	ScreenWalk(final List<String> plan, final Path out, final String target,
		final ScreenLanguage language)
	{
		this.plan = plan;
		this.out = out;
		this.target = target;
		this.language = language;
	}

	static List<String> readPlan(final Path file) throws IOException
	{
		List<String> names = new ArrayList<>();
		for (String line : Files.readAllLines(file, StandardCharsets.UTF_8))
		{
			if (!line.isBlank())
			{
				names.add(line.strip());
			}
		}
		if (names.isEmpty())
		{
			throw new IOException("the plan " + file + " lists no page");
		}
		return names;
	}

	/** Takes every page of the plan, then leaves the installer's JVM running to its own end. */
	void run()
	{
		try
		{
			Files.createDirectories(out);
			Robot robot = new Robot();
			for (String fileName : plan)
			{
				step(robot, fileName);
			}
		}
		catch (Throwable failure)
		{
			fail(failure);
		}
	}

	private void step(final Robot robot, final String fileName) throws Exception
	{
		String page = ScreenLanguage.pageOf(fileName);
		if (LANGUAGE_DIALOG.equals(page))
		{
			Window dialog = await(page, PAGE_SECONDS, () -> windowNamed("dialogPicker"));
			chooseLanguage(dialog);
			capture(robot, dialog, fileName);
			click(dialog, "okButtonLang");
		}
		else if (CREATE_DIRECTORY_DIALOG.equals(page))
		{
			Window dialog = await(page, PAGE_SECONDS, this::confirmationDialog);
			capture(robot, dialog, fileName);
			confirm(dialog);
		}
		else
		{
			Frame frame = await(page, PAGE_SECONDS, () -> frameShowing(page));
			long seconds = INSTALL_PANEL.equals(page) ? INSTALL_SECONDS : PAGE_SECONDS;
			await(page + " to be ready", seconds, () -> readyFor(frame, page));
			requireLanguage(frame, page);
			capture(robot, frame, fileName);
			leave(frame, page);
		}
	}

	/**
	 * Selects the run's language in the language dialog when it is not the preselected English, and
	 * fails unless the combo box holds it afterwards
	 */
	private void chooseLanguage(final Window dialog) throws Exception
	{
		if (language.nextButtonText() == null)
		{
			return;
		}
		List<Component> boxes = new ArrayList<>();
		collect(dialog, JComboBox.class, boxes);
		if (boxes.size() != 1)
		{
			throw new IllegalStateException(
				"the language dialog has " + boxes.size() + " combo boxes, one is expected");
		}
		JComboBox<?> box = (JComboBox<?>)boxes.get(0);
		String choice = onEdt(() -> select(box));
		if (choice == null)
		{
			throw new IllegalStateException("the language dialog offers no " + language.iso3());
		}
		Object selected = onEdt(box::getSelectedItem);
		if (!language.isChoice(selected))
		{
			throw new IllegalStateException(
				"the language dialog still has " + selected + " selected, not " + language.iso3());
		}
	}

	private String select(final JComboBox<?> box)
	{
		for (int index = 0; index < box.getItemCount(); index++)
		{
			Object item = box.getItemAt(index);
			if (language.isChoice(item))
			{
				box.setSelectedIndex(index);
				return item.toString();
			}
		}
		return null;
	}

	/**
	 * Fails closed unless the page shows the run's language: its title among the labels, the Next
	 * (or on the last page the Quit) button's text and, on the info page, the marker word of the
	 * page in that language. Nothing is checked for English.
	 */
	private void requireLanguage(final Frame frame, final String page) throws Exception
	{
		String headline = language.headline(page);
		if (headline == null)
		{
			return;
		}
		boolean last = FINISH_PANEL.equals(page);
		String buttonText = last ? language.quitButtonText() : language.nextButtonText();
		String buttonName = last ? "quitButton" : "nextButton";
		String marker = "HTMLInfoPanel".equals(page) ? language.infoPageMarker() : null;
		long deadline = System.nanoTime() + PAGE_SECONDS * 1_000_000_000L;
		String found;
		do
		{
			found = onEdt(() -> shownTexts(frame, buttonName));
			if (languageShown(found, headline, buttonText, marker))
			{
				return;
			}
			Thread.sleep(POLL_MILLISECONDS);
		}
		while (System.nanoTime() < deadline);
		throw new IllegalStateException("the page " + page + " does not show " + language.iso3()
			+ ": expected the title '" + headline + "', the button '" + buttonText + "'"
			+ (marker == null ? "" : " and the word '" + marker + "'") + ", it shows " + found);
	}

	private static boolean languageShown(final String found, final String headline,
		final String buttonText, final String marker)
	{
		return found.contains("label[" + headline + "]")
			&& found.contains("button[" + buttonText + "]")
			&& (marker == null || found.contains(marker));
	}

	/** The labels' texts, the named button's text and the text components' texts of a frame. */
	private String shownTexts(final Frame frame, final String buttonName)
	{
		StringBuilder texts = new StringBuilder();
		List<JLabel> labels = new ArrayList<>();
		collect(frame, JLabel.class, labels);
		for (JLabel label : labels)
		{
			if (label.isShowing() && label.getText() != null)
			{
				texts.append("label[").append(label.getText().replaceAll("<[^>]*>", "").strip())
					.append("] ");
			}
		}
		Component button = findNow(frame, buttonName);
		if (button instanceof AbstractButton abstractButton && abstractButton.getText() != null)
		{
			texts.append("button[").append(abstractButton.getText().strip()).append("] ");
		}
		List<JTextComponent> components = new ArrayList<>();
		collect(frame, JTextComponent.class, components);
		for (JTextComponent component : components)
		{
			if (component.isShowing() && component.getText() != null)
			{
				texts.append("text[").append(component.getText()).append("] ");
			}
		}
		return texts.toString();
	}

	private Frame frameShowing(final String page)
	{
		for (Frame frame : Frame.getFrames())
		{
			if (INSTALLER_FRAME.equals(frame.getClass().getName()) && frame.isShowing()
				&& page.equals(currentPanel(frame)))
			{
				return frame;
			}
		}
		return null;
	}

	private String currentPanel(final Container container)
	{
		for (Component child : container.getComponents())
		{
			if (child.isShowing() && isIzPanel(child.getClass()))
			{
				return child.getClass().getSimpleName();
			}
			if (child instanceof Container inner)
			{
				String found = currentPanel(inner);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private boolean isIzPanel(final Class<?> type)
	{
		for (Class<?> current = type; current != null; current = current.getSuperclass())
		{
			if (IZ_PANEL.equals(current.getName()))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * The install page is ready when its work is done, which unlocks the Next button; the others at
	 * once.
	 */
	private Boolean readyFor(final Frame frame, final String page) throws Exception
	{
		if (!INSTALL_PANEL.equals(page))
		{
			return Boolean.TRUE;
		}
		return nextEnabled(frame);
	}

	private Boolean nextEnabled(final Frame frame) throws Exception
	{
		AbstractButton next = button(frame, "nextButton");
		return onEdt(next::isEnabled) ? Boolean.TRUE : null;
	}

	private void leave(final Frame frame, final String page) throws Exception
	{
		if (LICENCE_PANEL.equals(page))
		{
			click(frame, "LicenceYesRadio");
			await("the licence to be accepted", PAGE_SECONDS, () -> nextEnabled(frame));
		}
		if (TARGET_PANEL.equals(page))
		{
			JTextField field = (JTextField)find(frame, "pathSelectionPanelPathTextField");
			SwingUtilities.invokeAndWait(() -> field.setText(target));
		}
		click(frame, FINISH_PANEL.equals(page) ? "quitButton" : "nextButton");
	}

	private Window confirmationDialog()
	{
		for (Window window : Window.getWindows())
		{
			if (window instanceof Dialog dialog && dialog.isShowing()
				&& !"dialogPicker".equals(dialog.getName()))
			{
				return dialog;
			}
		}
		return null;
	}

	private void confirm(final Window dialog) throws Exception
	{
		List<AbstractButton> buttons = new ArrayList<>();
		collect(dialog, AbstractButton.class, buttons);
		for (AbstractButton button : buttons)
		{
			String text = button.getText() == null ? "" : button.getText().strip();
			if ("OK".equalsIgnoreCase(text) || "Yes".equalsIgnoreCase(text)
				|| "Ja".equalsIgnoreCase(text))
			{
				SwingUtilities.invokeLater(button::doClick);
				return;
			}
		}
		if (buttons.isEmpty())
		{
			throw new IllegalStateException(
				"the dialog " + dialog + " has no button to confirm it with");
		}
		SwingUtilities.invokeLater(buttons.get(0)::doClick);
	}

	private void click(final Container container, final String name) throws Exception
	{
		AbstractButton button = button(container, name);
		SwingUtilities.invokeLater(button::doClick);
	}

	private AbstractButton button(final Container container, final String name) throws Exception
	{
		Component component = find(container, name);
		if (component instanceof AbstractButton button)
		{
			return button;
		}
		throw new IllegalStateException(name + " is no button: " + component);
	}

	private Component find(final Container container, final String name) throws Exception
	{
		Component found = await("the component " + name, PAGE_SECONDS,
			() -> findNow(container, name));
		return found;
	}

	private Component findNow(final Container container, final String name)
	{
		for (Component child : container.getComponents())
		{
			if (name.equals(child.getName()))
			{
				return child;
			}
			if (child instanceof Container inner)
			{
				Component found = findNow(inner, name);
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private <T extends Component> void collect(final Container container,
		final Class<? extends T> type, final List<T> into)
	{
		for (Component child : container.getComponents())
		{
			if (type.isInstance(child))
			{
				into.add(type.cast(child));
			}
			if (child instanceof Container inner)
			{
				collect(inner, type, into);
			}
		}
	}

	private Window windowNamed(final String name)
	{
		for (Window window : Window.getWindows())
		{
			if (window.isShowing() && name.equals(window.getName()))
			{
				return window;
			}
		}
		return null;
	}

	private void capture(final Robot robot, final Window window, final String fileName)
		throws Exception
	{
		onEdt(() -> {
			window.toFront();
			return Boolean.TRUE;
		});
		settle();
		Rectangle area = onEdt(() -> frameArea(window));
		BufferedImage image = robot.createScreenCapture(area);
		ImageIO.write(image, "png", out.resolve(fileName).toFile());
		Files.writeString(out.resolve(REPORT), fileName + "\n", StandardCharsets.UTF_8,
			StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	/** The window with the decoration the window manager draws around it, inside the screen. */
	private Rectangle frameArea(final Window window)
	{
		Point origin = window.getLocationOnScreen();
		Insets insets = window.getInsets();
		Rectangle area = new Rectangle(origin.x - insets.left, origin.y - insets.top,
			window.getWidth() + insets.left + insets.right,
			window.getHeight() + insets.top + insets.bottom);
		Rectangle screen = new Rectangle(GraphicsEnvironment.getLocalGraphicsEnvironment()
			.getDefaultScreenDevice().getDefaultConfiguration().getBounds());
		return area.intersection(screen);
	}

	/** Lets the page be painted: the event queue is idle, waited for twice with a pause between. */
	private void settle() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
		});
		Thread.sleep(SETTLE_MILLISECONDS);
		SwingUtilities.invokeAndWait(() -> {
		});
	}

	private <T> T onEdt(final Supplier<T> supplier)
		throws InterruptedException, InvocationTargetException
	{
		List<T> holder = new ArrayList<>(1);
		SwingUtilities.invokeAndWait(() -> holder.add(supplier.get()));
		return holder.get(0);
	}

	private <T> T await(final String what, final long seconds, final Poll<T> poll) throws Exception
	{
		long deadline = System.nanoTime() + seconds * 1_000_000_000L;
		while (System.nanoTime() < deadline)
		{
			T found = poll.get();
			if (found != null)
			{
				return found;
			}
			Thread.sleep(POLL_MILLISECONDS);
		}
		throw new IllegalStateException("did not see " + what + " within " + seconds + " seconds");
	}


	private void fail(final Throwable failure)
	{
		try
		{
			Files.writeString(out.resolve(REPORT), FAILED + failure + "\n", StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
		catch (IOException e)
		{
			e.printStackTrace();
		}
		failure.printStackTrace();
		Runtime.getRuntime().halt(3);
	}

	/** A look at the screen that finds what it waits for, or nothing yet. */
	@FunctionalInterface
	private interface Poll<T>
	{
		T get() throws Exception;
	}
}
