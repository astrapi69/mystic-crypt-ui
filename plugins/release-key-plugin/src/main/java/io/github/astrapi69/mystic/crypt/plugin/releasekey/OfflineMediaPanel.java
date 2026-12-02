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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.ui.form.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The offline media view, stage 1b of #642: what the folder of a mounted offline medium holds of
 * the keys copied onto it - per key whether the secret copy holds the primary key or only a stub,
 * whether the public copy is there, whether the revocation certificate verifies, and when the key
 * expires - and which working folders of the release-key steps are still on this machine. It reads,
 * it never writes, and it reads a medium only once its folder is named.
 */
public class OfflineMediaPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** The size the table asks for, so the window opens wide enough to read a row */
	private static final Dimension PREFERRED_TABLE_SIZE = new Dimension(900, 120);

	/** The height the table keeps when the window has nothing left to give */
	private static final int MINIMUM_TABLE_HEIGHT = 48;

	/** Everything the user typed and the last reading; the field below writes into it */
	private final transient OfflineMediaPanelModel modelObject = new OfflineMediaPanelModel();

	/** The home the working folders of the release-key steps are looked for in */
	private final transient Path userHome;

	private final JMTextField txtMediumFolder = new JMTextField(40);
	private final DefaultTableModel keyModel = new DefaultTableModel(MediumRows.COLUMNS.toArray(),
		0)
	{
		private static final long serialVersionUID = 1L;

		@Override
		public boolean isCellEditable(int row, int column)
		{
			// the table shows what the medium holds; it is read, never edited
			return false;
		}
	};
	private final JTable tblMediumKeys = new JTable(keyModel);
	private final JLabel lblMediumResult = new JLabel(" ");
	private final JLabel lblWorkingCopies = new JLabel(" ");

	/**
	 * Builds the view for the home of the user who runs the application
	 */
	public OfflineMediaPanel()
	{
		this(Path.of(System.getProperty("user.home")));
	}

	/**
	 * Builds the view
	 *
	 * @param userHome
	 *            the home the working folders of the release-key steps are looked for in
	 */
	OfflineMediaPanel(final Path userHome)
	{
		super(ToolForm.newLayout());
		this.userHome = userHome;
		txtMediumFolder.setPropertyModel(
			LambdaModel.of(modelObject::getMediumFolderPath, modelObject::setMediumFolderPath));
		describeComponents();
		layoutComponents();
		onRead();
	}

	/**
	 * Gets what the view holds
	 *
	 * @return the model the field is bound to
	 */
	public OfflineMediaPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		txtMediumFolder.setName("txtMediumFolder");
		tblMediumKeys.setName("tblMediumKeys");
		lblMediumResult.setName("lblMediumResult");
		lblWorkingCopies.setName("lblWorkingCopies");
		lblMediumResult.setFont(lblMediumResult.getFont().deriveFont(Font.BOLD));
		txtMediumFolder
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.medium.tooltip.folder",
				"the folder on the mounted medium that holds the copies, for example "
					+ "/media/you/stick/release-key-offline"));
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtMediumFolder);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.medium.intro",
			"What an offline medium holds of a key: the copies <keyid>-secret.asc, "
				+ "<keyid>-public.asc and <keyid>-revoke.asc, and ownertrust.txt. Nothing is "
				+ "written to it and nothing is decrypted.")),
			ToolForm.INTRO_ROW);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.medium.label.folder", "Medium folder:")));
		add(txtMediumFolder, ToolForm.FIELD + ", split 2");
		add(button("btnBrowseMedium", "...", event -> onBrowse(), ReleaseKeyMessages
			.getString("releasekey.medium.tooltip.browse", "choose the folder on the medium")));
		add(ToolForm.buttons(button("btnReadMedium",
			ReleaseKeyMessages.getString("releasekey.button.read", "Read"), event -> onRead(),
			ReleaseKeyMessages.getString("releasekey.medium.tooltip.read",
				"reads the folder above, and looks for the working folders on this machine"))),
			ToolForm.BUTTON_ROW);
		JScrollPane tableScrollPane = new JScrollPane(tblMediumKeys);
		tableScrollPane.setPreferredSize(PREFERRED_TABLE_SIZE);
		tableScrollPane
			.setMinimumSize(new Dimension(ToolForm.MINIMUM_FIELD_WIDTH, MINIMUM_TABLE_HEIGHT));
		add(tableScrollPane, ToolForm.GROWING);
		add(lblMediumResult, ToolForm.RESULT_LINE);
		add(lblWorkingCopies, ToolForm.RESULT_LINE);
	}

	private void onBrowse()
	{
		String typed = modelObject.getMediumFolderPath();
		JFileChooser chooser = new JFileChooser(
			typed == null || typed.isBlank() ? userHome.toFile() : new File(typed.trim()));
		chooser.setDialogTitle(
			ReleaseKeyMessages.getString("releasekey.medium.chooser.title", "Medium folder"));
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			modelObject.setMediumFolderPath(chooser.getSelectedFile().getAbsolutePath());
			txtMediumFolder.setText(modelObject.getMediumFolderPath());
		}
	}

	private void onRead()
	{
		MediumReport report = OfflineMediumStatus.read(modelObject.getMediumFolderPath());
		modelObject.setReport(report);
		keyModel.setRowCount(0);
		for (List<String> row : MediumRows.of(report.keys(), LocalDate.now(ZoneOffset.UTC)))
		{
			keyModel.addRow(row.toArray());
		}
		lblMediumResult.setText(report.message());
		modelObject.setWorkingCopies(WorkingCopies.in(userHome));
		lblWorkingCopies.setText(WorkingCopies.describe(modelObject.getWorkingCopies(), userHome));
	}

	private static JButton button(final String name, final String text,
		final ActionListener listener, final String tooltip)
	{
		JButton button = new JButton(text);
		button.setName(name);
		button.addActionListener(listener);
		button.setToolTipText(tooltip);
		return button;
	}
}
