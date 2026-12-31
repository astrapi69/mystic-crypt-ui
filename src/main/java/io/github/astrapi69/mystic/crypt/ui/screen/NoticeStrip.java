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

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import io.github.astrapi69.icon.ImageIconFactory;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.plugin.api.PluginNotice;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;

/**
 * The strip at the lower edge of the main window with what the plugins say without being asked
 * (#642): one row per notice, with the button of its action and one that dismisses it. Without a
 * notice the strip takes no room, and it never takes the focus.
 */
public class NoticeStrip extends JPanel
{

	/** The Constant serialVersionUID. */
	private static final long serialVersionUID = 1L;

	/** Told which notice the user dismissed */
	private final transient Consumer<PluginNotice> dismissal;

	/**
	 * A strip without a notice
	 *
	 * @param dismissal
	 *            told which notice the user dismissed
	 */
	public NoticeStrip(final Consumer<PluginNotice> dismissal)
	{
		this.dismissal = dismissal;
		setName("pnlNotices");
		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));
		setVisible(false);
	}

	/**
	 * Shows the given notices in place of the ones that are there
	 *
	 * @param notices
	 *            the notices, empty to take the strip away
	 */
	public void showNotices(final List<PluginNotice> notices)
	{
		removeAll();
		int row = 1;
		for (PluginNotice notice : notices)
		{
			add(rowOf(notice, row++));
		}
		fitToItsRows();
	}

	private JPanel rowOf(final PluginNotice notice, final int number)
	{
		JLabel lblNotice = TextAsWritten.label(notice.text());
		lblNotice.setName("lblNotice" + number);
		lblNotice
			.setIcon(ImageIconFactory.newImageIcon("io/github/astrapi69/silk/icons/error.png"));
		lblNotice.setToolTipText(TextAsWritten.plain(notice.text()));
		JButton btnNotice = new JButton(notice.actionName());
		btnNotice.setName("btnNotice" + number);
		btnNotice.addActionListener(event -> notice.action().run());
		JButton btnDismissNotice = new JButton(
			Messages.getString("notice.strip.button.dismiss", "Dismiss"));
		btnDismissNotice.setName("btnDismissNotice" + number);
		btnDismissNotice.setToolTipText(Messages.getString("notice.strip.tooltip.dismiss",
			"takes this notice away until the application is started again"));

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
		buttons.add(btnNotice);
		buttons.add(btnDismissNotice);
		JPanel row = new JPanel(new BorderLayout(6, 0));
		row.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 2));
		row.add(lblNotice, BorderLayout.CENTER);
		row.add(buttons, BorderLayout.LINE_END);
		btnDismissNotice.addActionListener(event -> {
			dismissal.accept(notice);
			remove(row);
			fitToItsRows();
		});
		return row;
	}

	private void fitToItsRows()
	{
		setVisible(getComponentCount() > 0);
		revalidate();
		repaint();
	}
}
