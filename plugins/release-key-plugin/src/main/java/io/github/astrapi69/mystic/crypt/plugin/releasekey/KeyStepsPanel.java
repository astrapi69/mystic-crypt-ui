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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.awt.Dimension;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import javax.swing.ComboBoxModel;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;

/**
 * The window that leads through the steps with a release key (#642): what the GnuPG home knows of
 * the key now, the steps in the order that keeps every signature checkable, and a button that opens
 * the window of the chosen one. It reads the home and changes nothing itself
 */
public class KeyStepsPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** The label of a text area stands at its top */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	private static final Dimension PREFERRED_TABLE_SIZE = new Dimension(760, 190);

	/** The height the table keeps when the window has nothing left to give */
	private static final int MINIMUM_TABLE_HEIGHT = 60;

	/** How wide the number, the step and the window ask to be */
	private static final List<Integer> COLUMN_WIDTHS = List.of(50, 440, 270);

	/** Everything this window holds; the components below write into it */
	private final transient KeyStepsPanelModel modelObject = new KeyStepsPanelModel();

	/** Where the windows of the steps are opened */
	private final transient HostWindow hostWindow;

	private final JMTextArea txtReleaseKey = new JMTextArea(4, 40);
	private final JMComboBox<KeyOccasion, ComboBoxModel<KeyOccasion>> cmbOccasion = new JMComboBox<>();
	private final DefaultTableModel stepModel = new DefaultTableModel(
		new Object[] { ReleaseKeyMessages.getString("releasekey.steps.column.number", "step"),
				ReleaseKeyMessages.getString("releasekey.steps.column.text", "what to do"),
				ReleaseKeyMessages.getString("releasekey.steps.column.window", "window") },
		0);
	private final JTable tblSteps = TextAsWritten.inTheCellsOf(new JTable(stepModel));
	private final transient AnswerRows stepRows = new AnswerRows(this, "Step", 4,
		ReleaseKeyMessages.getString("releasekey.steps.tooltip.details",
			"why the chosen step is taken, and what to look out for"));

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param hostWindow
	 *            where the windows of the steps are opened
	 */
	public KeyStepsPanel(final HostWindow hostWindow)
	{
		super(ToolForm.newLayout());
		this.hostWindow = hostWindow;
		describeComponents();
		bindComponents();
		layoutComponents();
		onRead();
		onOccasion();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public KeyStepsPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		txtReleaseKey.setName("txtReleaseKey");
		txtReleaseKey.setEditable(false);
		txtReleaseKey.setLineWrap(true);
		txtReleaseKey.setWrapStyleWord(true);
		txtReleaseKey.setToolTipText(ReleaseKeyMessages.getString("releasekey.steps.tooltip.key",
			"the release key and its subkeys that sign, as your GnuPG home knows them now"));
		cmbOccasion.setName("cmbOccasion");
		cmbOccasion.setModel(new EnumComboBoxModel<>(KeyOccasion.class, modelObject.getOccasion()));
		cmbOccasion.setToolTipText(ReleaseKeyMessages.getString("releasekey.steps.tooltip.occasion",
			"decides which steps are taken in which order"));
		tblSteps.setName("tblSteps");
		tblSteps.setToolTipText(ReleaseKeyMessages.getString("releasekey.steps.tooltip.steps",
			"the steps from the first to the last; choose one to read why it is taken"));
		tblSteps.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		// the table is there to choose a step from, and without an editor no cell can be typed in
		tblSteps.setDefaultEditor(Object.class, null);
		for (int column = 0; column < COLUMN_WIDTHS.size(); column++)
		{
			tblSteps.getColumnModel().getColumn(column)
				.setPreferredWidth(COLUMN_WIDTHS.get(column));
		}
	}

	private void bindComponents()
	{
		cmbOccasion
			.setPropertyModel(LambdaModel.of(modelObject::getOccasion, modelObject::setOccasion));
		cmbOccasion.addActionListener(event -> onOccasion());
		tblSteps.getSelectionModel().addListSelectionListener(event -> onStep());
	}

	private void layoutComponents()
	{
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.steps.intro",
			"Leads through the steps with a release key, in the order in which every signature that "
				+ "counts can be checked all the time. Each step is done in a window of its own, which the "
				+ "button opens. This window reads your GnuPG home and changes nothing.")),
			ToolForm.INTRO_ROW);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.label.release.key", "Release key:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtReleaseKey), ToolForm.KEY_AREA);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.steps.label.occasion", "What happens:")));
		add(cmbOccasion, ToolForm.FIELD);
		JScrollPane tableScrollPane = new JScrollPane(tblSteps);
		tableScrollPane.setPreferredSize(PREFERRED_TABLE_SIZE);
		tableScrollPane
			.setMinimumSize(new Dimension(ToolForm.MINIMUM_FIELD_WIDTH, MINIMUM_TABLE_HEIGHT));
		add(tableScrollPane, ToolForm.GROWING);
		stepRows.addToTheWindow();
		add(ToolForm.buttons(
			ReleaseKeyForms.button("btnOpenStep",
				ReleaseKeyMessages.getString("releasekey.steps.button.open", "Open the Window"),
				event -> onOpen(),
				ReleaseKeyMessages.getString("releasekey.steps.tooltip.open",
					"opens the window the chosen step is done in")),
			ReleaseKeyForms.button("btnReadReleaseKey",
				ReleaseKeyMessages.getString("releasekey.steps.button.read", "Read Again"),
				event -> onRead(),
				ReleaseKeyMessages.getString("releasekey.steps.tooltip.read",
					"reads your GnuPG home and the settings again, after an import for one"))),
			ToolForm.BUTTON_ROW);
	}

	private void onRead()
	{
		txtReleaseKey.setText(ReleaseKeySituation.of(ReleaseKeySettingsContribution.gnuPgHome(),
			ReleaseKeySettingsContribution.releaseKey(), LocalDate.now(ZoneOffset.UTC)));
		txtReleaseKey.setCaretPosition(0);
	}

	/** Lists the steps of the occasion and chooses the first one */
	private void onOccasion()
	{
		stepModel.setRowCount(0);
		for (KeyStep step : modelObject.getOccasion().steps())
		{
			stepModel
				.addRow(new Object[] { stepModel.getRowCount() + 1, step.text(), step.title() });
		}
		tblSteps.setRowSelectionInterval(0, 0);
	}

	private void onStep()
	{
		int chosenRow = tblSteps.getSelectedRow();
		// none while the steps of another occasion are listed
		if (chosenRow >= 0)
		{
			modelObject.setStep(chosenRow);
			KeyStep step = modelObject.chosenStep();
			stepRows.show(new KeyReport(false, step.text(), step.why()));
		}
	}

	private void onOpen()
	{
		modelObject.chosenStep().openOn(hostWindow);
	}
}
