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

import java.awt.Font;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that hands a file with keys to gpg (#642): a new subkey, a copy for this computer or a
 * public key with a revocation. gpg writes into its home, this application never does, and the user
 * reads what the file holds before gpg takes it
 */
public class GnuPgImportPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	/** Everything this window holds; every component below writes into it */
	private final transient GnuPgImportPanelModel modelObject = new GnuPgImportPanelModel();

	/** The gpg of this computer */
	private final transient GnuPgProgram gnuPg;

	/** Asks whether gpg may take the file */
	private final transient ImportQuestions questions;

	private final JMTextField txtImportHome = new JMTextField(40);
	private final JMTextField txtImportFile = new JMTextField(40);
	private final JLabel lblImportResult = TextAsWritten.label(" ");
	private final JMTextArea txtImportDetails = new JMTextArea(6, 40);

	/** Held as a field, because it is off while gpg reads the file */
	private final JButton btnImportFile = ReleaseKeyForms.button("btnImportFile",
		ReleaseKeyMessages.getString("releasekey.import.button.import", "Import..."),
		event -> onImport(), ReleaseKeyMessages.getString("releasekey.import.tooltip.import",
			"shows what the file holds and asks before gpg takes it"));

	/** Builds the window for the configured home and the gpg of this computer */
	public GnuPgImportPanel()
	{
		this(new GnuPgProgram(), new ImportDialogs());
	}

	/**
	 * Builds the window for the configured home
	 *
	 * @param gnuPg
	 *            the gpg that takes the file
	 * @param questions
	 *            asks whether it may
	 */
	GnuPgImportPanel(final GnuPgProgram gnuPg, final ImportQuestions questions)
	{
		super(ToolForm.newLayout());
		this.gnuPg = gnuPg;
		this.questions = questions;
		modelObject.setGnuPgHomePath(ReleaseKeySettingsContribution.gnuPgHome().toString());
		describeComponents();
		bindComponents();
		layoutComponents();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public GnuPgImportPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		txtImportHome.setName("txtImportHome");
		txtImportHome.setToolTipText(ReleaseKeyMessages.getString("releasekey.import.tooltip.home",
			"the GnuPG home gpg takes the file into, for example ~/.gnupg"));
		txtImportFile.setName("txtImportFile");
		txtImportFile.setToolTipText(ReleaseKeyMessages.getString("releasekey.import.tooltip.file",
			"a file with keys, for example a new signing subkey or a public key with a revocation; "
				+ "it stays as it is"));
		lblImportResult.setName("lblImportResult");
		lblImportResult.setFont(lblImportResult.getFont().deriveFont(Font.BOLD));
		txtImportDetails.setName("txtImportDetails");
		txtImportDetails.setEditable(false);
		txtImportDetails.setLineWrap(true);
		txtImportDetails.setWrapStyleWord(true);
		txtImportDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.import.tooltip.details",
				"what changed in the GnuPG home, or why nothing was imported"));
	}

	private void bindComponents()
	{
		txtImportHome.setPropertyModel(
			LambdaModel.of(modelObject::getGnuPgHomePath, modelObject::setGnuPgHomePath));
		txtImportFile
			.setPropertyModel(LambdaModel.of(modelObject::getKeyFile, modelObject::setKeyFile));
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtImportHome);
		ToolForm.sized(txtImportFile);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.import.intro",
			"Hands a file with keys to gpg, for example a new signing subkey or the public key "
				+ "with a revocation. gpg itself writes into its home, and only after you read "
				+ "what the file holds. No passphrase is needed for it.")),
			ToolForm.INTRO_ROW);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.label.home", "GnuPG home:")));
		add(txtImportHome, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseImportHome", "...",
			event -> ReleaseKeyForms.chooseGnuPgHome(this, txtImportHome),
			ReleaseKeyMessages.getString("releasekey.tooltip.browse", "choose the GnuPG home")));
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.import.label.file", "File to import:")));
		add(txtImportFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseImportFile", "...", event -> onBrowseFile(),
			ReleaseKeyMessages.getString("releasekey.import.tooltip.browse.file",
				"choose the file with the keys")));
		add(ToolForm.buttons(btnImportFile), ToolForm.BUTTON_ROW);
		add(lblImportResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			"aligny top");
		add(ToolForm.scrolled(txtImportDetails), ToolForm.KEY_AREA);
	}

	private void onBrowseFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(modelObject.getKeyFile(),
			ReleaseKeyMessages.getString("releasekey.import.chooser.file", "File to import"));
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtImportFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private void onImport()
	{
		ImportTask task;
		try
		{
			task = GnuPgImporting.taskFor(modelObject);
		}
		catch (IllegalArgumentException refusal)
		{
			show(GnuPgImporting.notImported(refusal.getMessage()));
			return;
		}
		KeyWork.start(btnImportFile,
			ReleaseKeyMessages.getString("releasekey.import.running", "gpg reads the file"),
			() -> GnuPgImporting.importFile(task, gnuPg, this::isConfirmed),
			GnuPgImporting::notImported, this::show);
	}

	/** Asks on the event dispatch thread, for the work that waits for the answer beside it */
	private boolean isConfirmed(final ImportProposal proposal) throws IOException
	{
		FutureTask<Boolean> question = new FutureTask<>(() -> questions.mayImport(this, proposal));
		SwingUtilities.invokeLater(question);
		try
		{
			return question.get();
		}
		catch (InterruptedException interrupted)
		{
			Thread.currentThread().interrupt();
			throw (IOException)new InterruptedIOException("the question was interrupted")
				.initCause(interrupted);
		}
		catch (ExecutionException failed)
		{
			throw new IOException(failed.getCause());
		}
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblImportResult.setText(report.message());
		txtImportDetails.setText(report.details());
		txtImportDetails.setCaretPosition(0);
	}
}
