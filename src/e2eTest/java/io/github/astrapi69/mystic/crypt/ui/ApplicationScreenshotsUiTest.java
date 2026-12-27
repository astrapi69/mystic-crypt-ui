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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;
import javax.swing.JMenuItem;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.MenuId;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.app.file.xml.SampleVaults;
import io.github.astrapi69.mystic.crypt.panel.dbtree.DatabaseViewText;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.settings.FlatLafTheme;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A screenshot of the application's main window, its settings dialog and its edit-entry dialog in
 * every look the application offers, so the look of a change can be read from pictures and not only
 * from a test's numbers. It is no test of the application: it runs only through the task
 * {@code applicationScreenshotTest} of {@code gradle/application-screenshots.gradle}, which the
 * workflow {@code application-screenshots.yml} starts by hand, and is left out of every end-to-end
 * run by its tag.
 * <p>
 * A look is applied the way a user gets it: written into the settings of a throwaway home and
 * picked up by a fresh start of the application, not switched in a running window, which some
 * components would follow later than others. The vault is made without the window, with entries
 * whose icons differ, so the entry table's icon column has something to show.
 * <p>
 * Each window is photographed with {@link Robot#createScreenCapture} of the bounds the window has
 * on the screen once they have stopped moving: that is what the display really shows, with the
 * window manager's frame and whatever lies on top, which painting the component into an image would
 * leave out. The run fails when a look cannot be applied, a window does not appear, a picture is
 * blank, or fewer pictures were taken than looks times windows.
 * <p>
 * The tag keeps this class out of the end-to-end runs. It is written as a literal on its own line
 * because gradle/testing.gradle finds the class by exactly that line and declares it without a
 * result there; a constant in its place hid the class from that search, and the end-to-end run
 * failed it as a class that left no result (run 50329134425).
 */
@Tag("application-screenshots")
class ApplicationScreenshotsUiTest extends AbstractUiTest
{

	private static final String PROPERTY = "mystic.crypt.ui.screenshots.";

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	private static final int MINIMUM_SIDE = 100;

	private static final int WINDOWS_PER_LOOK = 3;

	/** The entries of the first group: a title and the KeePass icon index of the entry */
	private static final String[][] BANK_ENTRIES = { { "Online banking", "66" },
			{ "Credit card", "29" }, { "Savings", "61" }, { "Tax office", "37" },
			{ "Insurance", "9" }, { "Pension fund", "0" }, { "Broker", "48" } };

	private static final String[][] MAIL_ENTRIES = { { "Work mail", "19" }, { "Private mail", "1" },
			{ "Mailing list", "34" }, { "Webmail", "46" } };

	private final List<String> report = new ArrayList<>();

	private final List<String> failures = new ArrayList<>();

	private int taken;

	@Test
	@DisplayName("every look the application offers is photographed: main window, settings and edit dialog")
	void everyLookIsPhotographed() throws Exception
	{
		Path out = Path.of(requiredProperty("out"));
		Files.createDirectories(out);
		String language = requiredProperty("language");
		List<String> looks = looksToPhotograph(System.getProperty(PROPERTY + "look", "all"));
		assertFalse(looks.isEmpty(), "no look to photograph");
		File databaseFile = SampleVaults.save(aVaultWithDifferentIcons(), tempHome,
			MASTER_PASSWORD.toCharArray());
		report.add("language: " + language + ", the JVM's locale is " + Locale.getDefault());
		report.add("screen: " + screenSize());
		for (int index = 0; index < looks.size(); index++)
		{
			String look = looks.get(index);
			try
			{
				if (index > 0)
				{
					shutdownApplication();
				}
				photographOneLook(out, language, look, databaseFile);
			}
			catch (Exception | AssertionError failed)
			{
				failures.add(look + ": " + failed);
				report.add("FAILED " + look + ": " + failed);
				shutdownApplication();
			}
		}
		report.add("pictures: " + taken + " of " + looks.size() * WINDOWS_PER_LOOK);
		Files.writeString(out.resolve("report.txt"), String.join("\n", report) + "\n",
			StandardCharsets.UTF_8);
		assertTrue(failures.isEmpty(), failures.size() + " look(s) failed: " + failures);
		assertEquals(looks.size() * WINDOWS_PER_LOOK, taken, "the number of pictures taken");
	}

	private void photographOneLook(final Path out, final String language, final String look,
		final File databaseFile) throws Exception
	{
		File configurationDirectory = new File(tempHome, ".config/mystic-crypt-ui");
		MysticCryptSettings settings = MysticCryptSettings.load(configurationDirectory);
		settings.setLookAndFeel(look);
		settings.save(configurationDirectory);
		GuiActionRunner.execute(() -> UIManager.setLookAndFeel(new MetalLookAndFeel()));
		ApplicationSteps application = signInWithExistingDatabase(databaseFile, MASTER_PASSWORD);
		String active = GuiActionRunner.execute(() -> UIManager.getLookAndFeel().getName());
		report.add(look + ": the application started in the look " + active);
		System.out.println("[screenshots] " + look + ": started in " + active);
		FrameFixture frame = application.showMainFrame();
		application.selectTreeRowByName(frame, "Banking");
		application.selectEntryRowByTitle(frame, BANK_ENTRIES[0][0]);
		JTable table = frame.table().target();
		report.add(look + ": icon column "
			+ GuiActionRunner.execute(() -> table.getColumnModel().getColumn(0).getWidth())
			+ " px wide, rows " + GuiActionRunner.execute(() -> table.getRowHeight()) + " px high");
		photograph(out, language, look, "01-main", frame.target());

		Set<Window> before = showingWindows();
		JMenuItem settingsItem = robot.finder().findByName(MenuId.SETTINGS.propertiesKey(),
			JMenuItem.class, false);
		// later: the dialog is modal, and a click that waited for it would wait for the dialog's
		// answer
		SwingUtilities.invokeLater(settingsItem::doClick);
		Dialog settingsDialog = awaitNewDialog(before);
		photograph(out, language, look, "02-settings", settingsDialog);
		new DialogFixture(robot, settingsDialog).button("btnCloseSettings").click();
		awaitGone(settingsDialog);

		before = showingWindows();
		openEditDialog(application, table);
		Dialog editDialog = awaitNewDialog(before);
		String editTitle = Messages.getString("dialog.edit.crypt.entry.title", "Edit Crypt Entry");
		assertEquals(editTitle, GuiActionRunner.execute(() -> editDialog.getTitle()),
			"the dialog that opened is not the edit dialog");
		photograph(out, language, look, "03-edit-entry", editDialog);
		GuiActionRunner.execute(() -> editDialog.dispose());
		awaitGone(editDialog);
	}

	/** Right-clicks the selected row as the other steps do and chooses the popup's edit item */
	private void openEditDialog(final ApplicationSteps application, final JTable table)
	{
		GuiActionRunner.execute(() -> {
			Rectangle cell = table.getCellRect(table.getSelectedRow(), 0, true);
			int x = cell.x + cell.width / 2;
			int y = cell.y + cell.height / 2;
			long now = System.currentTimeMillis();
			for (int id : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED,
					MouseEvent.MOUSE_CLICKED })
			{
				table.dispatchEvent(new MouseEvent(table, id, now, InputEvent.BUTTON3_DOWN_MASK, x,
					y, 1, true, MouseEvent.BUTTON3));
			}
		});
		robot.waitForIdle();
		application.chooseFromShowingPopup(DatabaseViewText.ENTRY_EDIT.text());
	}

	private void photograph(final Path out, final String language, final String look,
		final String window, final Window target) throws Exception
	{
		UiTestSpeed.activate(target);
		Rectangle bounds = UiTestSpeed.awaitSettled(target)[0];
		Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
			.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
		assertTrue(screen.contains(bounds),
			window + " of " + look + " is at " + bounds + ", not within the screen " + screen);
		BufferedImage image = new Robot().createScreenCapture(bounds);
		requireAPicture(image, window + " of " + look);
		File file = out.resolve(language + "-" + slug(look) + "-" + window + ".png").toFile();
		assertTrue(ImageIO.write(image, "png", file), "no PNG writer");
		assertTrue(file.length() > 0, file + " is empty");
		taken++;
		System.out.println("[screenshots] took " + file.getName());
		report.add(file.getName() + " " + bounds.width + "x" + bounds.height + " at " + bounds.x
			+ "," + bounds.y);
	}

	private static void requireAPicture(final BufferedImage image, final String what)
	{
		assertTrue(image.getWidth() >= MINIMUM_SIDE && image.getHeight() >= MINIMUM_SIDE,
			what + " is only " + image.getWidth() + "x" + image.getHeight() + " pixels");
		int first = image.getRGB(0, 0);
		for (int y = 0; y < image.getHeight(); y++)
		{
			for (int x = 0; x < image.getWidth(); x++)
			{
				if (image.getRGB(x, y) != first)
				{
					return;
				}
			}
		}
		throw new AssertionError(what + " is blank: every pixel is " + Integer.toHexString(first));
	}

	private static Set<Window> showingWindows()
	{
		return GuiActionRunner.execute(() -> Arrays.stream(Window.getWindows())
			.filter(Window::isShowing).collect(Collectors.toSet()));
	}

	private static Dialog newDialogOrNull(final Set<Window> before)
	{
		return GuiActionRunner.execute(() -> Arrays
			.stream(Window.getWindows()).filter(window -> window instanceof Dialog
				&& window.isShowing() && !before.contains(window))
			.map(Dialog.class::cast).findFirst().orElse(null));
	}

	private Dialog awaitNewDialog(final Set<Window> before)
	{
		Pause.pause(new Condition("a new dialog is showing")
		{
			@Override
			public boolean test()
			{
				return newDialogOrNull(before) != null;
			}
		}, 15000);
		return newDialogOrNull(before);
	}

	private void awaitGone(final Dialog dialog)
	{
		Pause.pause(new Condition("the dialog is closed")
		{
			@Override
			public boolean test()
			{
				return !GuiActionRunner.execute(() -> dialog.isShowing());
			}
		}, 10000);
	}

	/**
	 * The looks of the settings dialog's drop-down, which is what the application offers: those the
	 * JDK installs and FlatLaf's four
	 */
	private static List<String> looksToPhotograph(final String wanted)
	{
		FlatLafTheme.installAll();
		List<String> offered = Arrays.stream(UIManager.getInstalledLookAndFeels())
			.map(UIManager.LookAndFeelInfo::getName).toList();
		if ("all".equalsIgnoreCase(wanted))
		{
			return offered;
		}
		return offered.stream().filter(name -> slug(name).equals(slug(wanted))).toList();
	}

	private static String slug(final String name)
	{
		return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
	}

	private static String screenSize()
	{
		Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
			.getDefaultScreenDevice().getDefaultConfiguration().getBounds();
		return bounds.width + "x" + bounds.height;
	}

	private static String requiredProperty(final String name)
	{
		String value = System.getProperty(PROPERTY + name);
		if (value == null || value.isBlank())
		{
			throw new IllegalStateException("the system property " + PROPERTY + name
				+ " is not set, run the task applicationScreenshotTest");
		}
		return value;
	}

	private static ApplicationModelBean aVaultWithDifferentIcons()
	{
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = BaseTreeNode
			.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder().id(1L)
			.value(element("root", List.of())).displayValue("root").leaf(false).build();
		root.addChild(group(2L, "Banking", BANK_ENTRIES, root));
		root.addChild(group(3L, "Mail", MAIL_ENTRIES, root));
		return ApplicationModelBean.builder().rootTreeAsMap(BaseTreeNodeTransformer.toKeyMap(root))
			.lastId(3L).build();
	}

	private static BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> group(
		final long id, final String name, final String[][] entries,
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> parent)
	{
		List<MysticCryptEntryModelBean> content = new ArrayList<>();
		for (String[] entry : entries)
		{
			content.add(MysticCryptEntryModelBean.builder().title(entry[0].toCharArray())
				.userName((entry[0].toLowerCase(Locale.ROOT).replace(' ', '.') + "@example.org")
					.toCharArray())
				.password(TestPasswords.throwawayChars()).url("https://example.org".toCharArray())
				.keePassIconIndex(Integer.valueOf(entry[1])).build());
		}
		return BaseTreeNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
			.id(id).value(element(name, content)).parent(parent).displayValue(name).leaf(false)
			.build();
	}

	private static GenericTreeElement<List<MysticCryptEntryModelBean>> element(final String name,
		final List<MysticCryptEntryModelBean> entries)
	{
		GenericTreeElement<List<MysticCryptEntryModelBean>> element = GenericTreeElement
			.<List<MysticCryptEntryModelBean>> builder().name(name).build();
		element.setDefaultContent(new ArrayList<>(entries));
		return element;
	}
}
