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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.LookAndFeel;
import javax.swing.ScrollPaneConstants;
import javax.swing.Timer;
import javax.swing.UIManager;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.formdev.flatlaf.FlatLightLaf;

/**
 * {@link CutOffContent} finds each of the defects it is there for, and none in a panel that has
 * room
 */
class CutOffContentTest
{

	private static final Dimension ROOM = new Dimension(400, 200);

	/** Longer than a window has to stand still before it is read */
	private static final int LAYOUT_DELAY_MILLIS = 1000;

	static Stream<Arguments> aPanelWithADefect()
	{
		return Stream
			.of(Arguments.of("a button that ends to the right of its panel", content(() -> {
				JPanel panel = roomy();
				put(panel, new JButton("Save"), 350, 10, 90, 30);
				return panel;
			}), "JButton 'Save' at 350,10 to 440,40 ends outside JPanel of 400x200"),
				Arguments.of("a button that ends below its panel", content(() -> {
					JPanel panel = roomy();
					put(panel, new JButton("Save"), 10, 180, 90, 30);
					return panel;
				}), "JButton 'Save' at 10,180 to 100,210 ends outside JPanel of 400x200"),
				Arguments.of("a label on top of a button", content(() -> {
					JPanel panel = roomy();
					put(panel, new JLabel("Name"), 10, 10, 90, 30);
					put(panel, new JButton("Save"), 80, 20, 90, 30);
					return panel;
				}), "JLabel 'Name' at 10,10 to 100,40 overlaps JButton 'Save' at 80,20 to 170,50"),
				Arguments.of("a label narrower than its text", content(() -> {
					JPanel panel = roomy();
					put(panel, new JLabel("the whole sentence"), 10, 10, 20, 30);
					return panel;
				}), "JLabel 'the whole sentence' is 20x30, its text needs "),
				Arguments.of("a combo box narrower than its value", content(() -> {
					JPanel panel = roomy();
					put(panel, new JComboBox<>(new String[] { "a long algorithm name" }), 10, 10,
						40, 30);
					return panel;
				}), "JComboBox 'a long algorithm name' is 40x30, its text needs "),
				Arguments.of("a wrapped label lower than its lines", content(() -> {
					JPanel panel = roomy();
					put(panel, new JLabel("<html>one<br>two<br>three</html>"), 10, 10, 200, 20);
					return panel;
				}), "JLabel '<html>one<br>two<br>three</html>' is 200x20, its text needs "),
				Arguments.of("a text that no scroll bar reaches", content(() -> {
					JPanel panel = roomy();
					JScrollPane scrollPane = new JScrollPane(new JTextArea("line\n".repeat(30)),
						ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
						ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
					put(panel, scrollPane, 10, 10, 200, 60);
					scrollPane.doLayout();
					scrollPane.getViewport().doLayout();
					return panel;
				}), "and has no scroll bar for the rest"));
	}

	private static Supplier<JPanel> content(final Supplier<JPanel> panel)
	{
		return panel;
	}

	private static JPanel roomy()
	{
		JPanel panel = new JPanel(null);
		panel.setSize(ROOM);
		return panel;
	}

	private static void put(final JPanel panel, final JComponent component, final int left,
		final int top, final int width, final int height)
	{
		component.setBounds(left, top, width, height);
		panel.add(component);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("aPanelWithADefect")
	void of_namesTheDefect(final String described, final Supplier<JPanel> panel,
		final String expected)
	{
		List<String> defects = GuiActionRunner.execute(() -> CutOffContent.of(panel.get()));

		assertEquals(1, defects.size(), described + ": " + defects);
		assertTrue(defects.get(0).contains(expected), defects.get(0));
	}

	@Test
	@DisplayName("a panel with room for everything, a hidden component and scrolled text has no defect")
	void of_isEmpty_whenEverythingHasRoom()
	{
		List<String> defects = GuiActionRunner.execute(() -> {
			JPanel panel = roomy();
			put(panel, new JLabel("Name"), 10, 10, 90, 30);
			put(panel, new JButton("Save"), 110, 10, 120, 30);
			JButton hidden = new JButton("Hidden");
			put(panel, hidden, 110, 10, 20, 5);
			hidden.setVisible(false);
			JScrollPane scrollPane = new JScrollPane(new JTextArea("line\n".repeat(30)));
			put(panel, scrollPane, 10, 60, 200, 60);
			scrollPane.doLayout();
			scrollPane.getViewport().doLayout();
			return CutOffContent.of(panel);
		});

		assertEquals(List.of(), defects);
	}

	/** A dialog whose content is laid out for a new size only after it is allowed to */
	private static final class LaidOutLater extends JDialog
	{

		private static final long serialVersionUID = 1L;

		private boolean held;

		@Override
		public void validate()
		{
			if (!held)
			{
				super.validate();
			}
		}
	}

	@Test
	@DisplayName("a dialog that has a new size already is read once its content is laid out for it")
	void onceLaidOut_isEmpty_whenTheContentFollowsTheNewSizeLater()
	{
		LaidOutLater dialog = GuiActionRunner.execute(() -> {
			LaidOutLater shown = new LaidOutLater();
			shown.setTitle("laid out later");
			shown.add(new JLabel("Name"));
			shown.setSize(ROOM);
			shown.setVisible(true);
			return shown;
		});
		try
		{
			UiTestSpeed.awaitSettled(dialog);
			List<String> rightAway = GuiActionRunner.execute(() -> {
				dialog.held = true;
				dialog.setSize(ROOM.width - 100, ROOM.height);
				Timer layout = new Timer(LAYOUT_DELAY_MILLIS, event -> {
					dialog.held = false;
					dialog.validate();
				});
				layout.setRepeats(false);
				layout.start();
				return CutOffContent.of(dialog);
			});

			assertEquals(1, rightAway.size(), "the state the reading has to wait for");
			assertTrue(rightAway.get(0).contains("ends outside LaidOutLater"), rightAway.get(0));
			assertEquals(List.of(), CutOffContent.onceLaidOut(dialog));
		}
		finally
		{
			GuiActionRunner.execute(dialog::dispose);
		}
	}

	/**
	 * FlatLaf gives both arrow buttons of a spinner the same height and lets them share one row of
	 * pixels when the height is odd, which depends on the font of the machine (run 51905168067)
	 */
	@Test
	@DisplayName("the arrow buttons of a spinner are placed by the look, and are no defect at any height")
	void of_isEmpty_whenALookPutsTheArrowsOfASpinnerOnTheSamePixels() throws Exception
	{
		LookAndFeel before = UIManager.getLookAndFeel();
		try
		{
			List<String> defects = GuiActionRunner.execute(() -> {
				UIManager.setLookAndFeel(new FlatLightLaf());
				List<String> atEveryHeight = new ArrayList<>();
				for (int height = 20; height < 27; height++)
				{
					JPanel panel = roomy();
					JSpinner spinner = new JSpinner();
					put(panel, spinner, 10, 10, 74, height);
					spinner.doLayout();
					atEveryHeight.addAll(CutOffContent.of(panel));
				}
				return atEveryHeight;
			});

			assertEquals(List.of(), defects);
		}
		finally
		{
			GuiActionRunner.execute(() -> UIManager.setLookAndFeel(before));
		}
	}
}
