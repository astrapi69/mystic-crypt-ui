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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.KeyCopying.KeyCopier;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that copies secret keys of a release key into files of their own (#642, steps 4 and 6
 * of the release-key steps): onto the two offline media, or the signing subkey alone for a build
 * server. A protected process of the application works with the keys, every copy is tried once it
 * is written, and the passphrases are asked for at the click and stay in no field
 */
public class KeyCopyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = Logger.getLogger(KeyCopyPanel.class.getName());

	/** The label of a text area stands at its top */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	private static final Dimension PREFERRED_TABLE_SIZE = new Dimension(760, 110);

	/** The height the table keeps when the window has nothing left to give */
	private static final int MINIMUM_TABLE_HEIGHT = 60;

	/** Everything this window holds; every component below writes into it */
	private final transient KeyCopyPanelModel modelObject = new KeyCopyPanelModel();

	/** Copies the keys */
	private final transient KeyCopier copier;

	/** Tries a copy */
	private final transient CopyTrial trial;

	/** Asks for the passphrases */
	private final transient CopyQuestions questions;

	/** The home with the working folders of the release-key steps */
	private final transient Path userHome;

	/** What was last proposed as the new file, which is replaced as long as nobody changed it */
	private String proposedFile = "";

	private final JMTextField txtSecretKeyFile = new JMTextField(40);
	private final JLabel lblKeysInFile = TextAsWritten.label(" ");
	private final KeyCopyTableModel keyTable = new KeyCopyTableModel(modelObject);
	private final JTable tblKeysInFile = TextAsWritten.inTheCellsOf(new JTable(keyTable));
	private final JMComboBox<CopyPurpose, ComboBoxModel<CopyPurpose>> cmbCopyPurpose = new JMComboBox<>();
	private final JMTextField txtFirstCopy = new JMTextField(40);
	private final JMTextField txtSecondCopy = new JMTextField(40);
	private final JButton btnBrowseSecondCopy = ReleaseKeyForms.button("btnBrowseSecondCopy", "...",
		event -> onBrowseCopy(txtSecondCopy), ReleaseKeyMessages.getString(
			"releasekey.copy.tooltip.browse.second", "choose the file on the second medium"));
	private final JLabel lblCopyResult = TextAsWritten.label(" ");
	private final JMTextArea txtCopyDetails = new JMTextArea(6, 40);

	/** Held as a field, because it is off while the keys are copied */
	private final JButton btnCopyKeys = ReleaseKeyForms.button("btnCopyKeys",
		ReleaseKeyMessages.getString("releasekey.copy.button.copy", "Copy the Keys"),
		event -> onCopy(), ReleaseKeyMessages.getString("releasekey.copy.tooltip.copy",
			"asks for the passphrases, writes the copy and tries it"));

	/**
	 * Builds the window, which copies the keys in the hardened process of the application and tries
	 * the copy with the gpg of this computer
	 */
	public KeyCopyPanel()
	{
		this(HostKeyMaintenance.current()::copySecretKeys,
			new CopyTrial(HostKeyMaintenance.current()::tryToSign, new GnuPgProgram()),
			new CopyDialogs(), Path.of(System.getProperty("user.home")));
	}

	/**
	 * Builds the window
	 *
	 * @param copier
	 *            copies the keys
	 * @param trial
	 *            tries a copy
	 * @param questions
	 *            asks what the window has to know at the click
	 * @param userHome
	 *            the home with the working folders of the release-key steps
	 */
	KeyCopyPanel(final KeyCopier copier, final CopyTrial trial, final CopyQuestions questions,
		final Path userHome)
	{
		super(ToolForm.newLayout());
		this.copier = copier;
		this.trial = trial;
		this.questions = questions;
		this.userHome = userHome;
		describeComponents();
		bindComponents();
		layoutComponents();
		onRead();
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public KeyCopyPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		describeTheKeys();
		describeTheCopies();
		describeTheAnswer();
	}

	private void describeTheKeys()
	{
		txtSecretKeyFile.setName("txtSecretKeyFile");
		txtSecretKeyFile.setToolTipText(ReleaseKeyMessages.getString("releasekey.copy.tooltip.file",
			"a file with secret keys, for example a copy on the offline medium; it is read, "
				+ "never changed"));
		lblKeysInFile.setName("lblKeysInFile");
		tblKeysInFile.setName("tblKeysInFile");
		tblKeysInFile.setToolTipText(ReleaseKeyMessages.getString("releasekey.copy.tooltip.keys",
			"a tick takes the key into the copy; a primary key that is not ticked is in it without "
				+ "its secret part"));
	}

	private void describeTheCopies()
	{
		cmbCopyPurpose.setName("cmbCopyPurpose");
		cmbCopyPurpose
			.setModel(new EnumComboBoxModel<>(CopyPurpose.class, CopyPurpose.OFFLINE_MEDIA));
		cmbCopyPurpose.setRenderer(new PurposeRenderer());
		cmbCopyPurpose.setToolTipText(ReleaseKeyMessages.getString(
			"releasekey.copy.tooltip.purpose",
			"a build server gets one signing subkey with a passphrase of its own, this computer "
				+ "gets subkeys, and neither ever gets the primary key"));
		txtFirstCopy.setName("txtFirstCopy");
		txtFirstCopy.setToolTipText(ReleaseKeyMessages.getString("releasekey.copy.tooltip.first",
			"the new file for the copy, readable for you alone; a file that is there is never "
				+ "overwritten"));
		txtSecondCopy.setName("txtSecondCopy");
		txtSecondCopy.setToolTipText(ReleaseKeyMessages.getString("releasekey.copy.tooltip.second",
			"the same copy on the second medium; empty when it is not at hand"));
	}

	private void describeTheAnswer()
	{
		lblCopyResult.setName("lblCopyResult");
		lblCopyResult.setFont(lblCopyResult.getFont().deriveFont(Font.BOLD));
		txtCopyDetails.setName("txtCopyDetails");
		txtCopyDetails.setEditable(false);
		txtCopyDetails.setLineWrap(true);
		txtCopyDetails.setWrapStyleWord(true);
		txtCopyDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.copy.tooltip.details",
				"which keys were copied and what the trial of the copy gave, or why none was "
					+ "copied"));
	}

	private void bindComponents()
	{
		txtSecretKeyFile.setPropertyModel(
			LambdaModel.of(modelObject::getSecretKeyFile, modelObject::setSecretKeyFile));
		cmbCopyPurpose
			.setPropertyModel(LambdaModel.of(modelObject::getPurpose, modelObject::setPurpose));
		txtFirstCopy
			.setPropertyModel(LambdaModel.of(modelObject::getFirstCopy, modelObject::setFirstCopy));
		txtSecondCopy.setPropertyModel(
			LambdaModel.of(modelObject::getSecondCopy, modelObject::setSecondCopy));
		cmbCopyPurpose.addActionListener(event -> onPurpose());
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtSecretKeyFile);
		ToolForm.sized(txtFirstCopy);
		ToolForm.sized(txtSecondCopy);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.copy.intro",
			"Copies secret keys into a file of their own, for the offline media, for a build "
				+ "server or for this computer. The file they are read from stays as it is. A process of its own works "
				+ "with the keys, protected against other programs as far as the system allows. "
				+ "Every copy is tried: it signs a probe, and gpg imports it into an empty keyring "
				+ "that is deleted again.")),
			ToolForm.INTRO_ROW);
		layoutTheKeys();
		layoutTheCopies();
		add(ToolForm.buttons(btnCopyKeys), ToolForm.BUTTON_ROW);
		add(lblCopyResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtCopyDetails), ToolForm.KEY_AREA);
	}

	private void layoutTheKeys()
	{
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.copy.label.file", "File with the keys:")));
		add(txtSecretKeyFile, ToolForm.FIELD + ", split 3");
		add(ReleaseKeyForms.button("btnBrowseSecretKeyFile", "...",
			event -> onBrowseSecretKeyFile(), ReleaseKeyMessages.getString(
				"releasekey.copy.tooltip.browse.file", "choose the file with the keys")));
		add(ReleaseKeyForms.button("btnReadSecretKeys",
			ReleaseKeyMessages.getString("releasekey.button.read", "Read"), event -> onRead(),
			ReleaseKeyMessages.getString("releasekey.copy.tooltip.read",
				"reads which keys the file holds, without a passphrase")));
		JScrollPane tableScrollPane = new JScrollPane(tblKeysInFile);
		tableScrollPane.setPreferredSize(PREFERRED_TABLE_SIZE);
		tableScrollPane
			.setMinimumSize(new Dimension(ToolForm.MINIMUM_FIELD_WIDTH, MINIMUM_TABLE_HEIGHT));
		add(tableScrollPane, ToolForm.GROWING);
		add(lblKeysInFile, ToolForm.RESULT_LINE);
	}

	private void layoutTheCopies()
	{
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.copy.label.purpose", "The copy is for:")));
		add(cmbCopyPurpose, ToolForm.FIELD);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.copy.label.first", "New file:")));
		add(txtFirstCopy, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseFirstCopy", "...", event -> onBrowseCopy(txtFirstCopy),
			ReleaseKeyMessages.getString("releasekey.copy.tooltip.browse.first",
				"choose where the copy is written")));
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.copy.label.second", "On the second medium:")));
		add(txtSecondCopy, ToolForm.FIELD + ", split 2");
		add(btnBrowseSecondCopy);
	}

	private void onBrowseSecretKeyFile()
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(modelObject.getSecretKeyFile(),
			ReleaseKeyMessages.getString("releasekey.copy.chooser.file", "File with the keys"));
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtSecretKeyFile.setText(chooser.getSelectedFile().getAbsolutePath());
			onRead();
		}
	}

	private void onBrowseCopy(final JMTextField field)
	{
		JFileChooser chooser = ReleaseKeyForms.fileChooser(
			field.getText().isBlank()
				? KeyCopying.proposedName(KeyCopying.chosenKeys(modelObject))
				: field.getText(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			field.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	/** Reads the keys of the file and ticks those the purpose starts with */
	private void onRead()
	{
		SecretKeysInFile keys = SecretKeysInFile.in(modelObject.getSecretKeyFile());
		modelObject.setKeys(keys);
		modelObject.setReadFile(modelObject.getSecretKeyFile());
		lblKeysInFile.setText(keys.message());
		tickTheProposedKeys();
	}

	private void onPurpose()
	{
		boolean offline = modelObject.getPurpose() == CopyPurpose.OFFLINE_MEDIA;
		txtSecondCopy.setEnabled(offline);
		btnBrowseSecondCopy.setEnabled(offline);
		if (txtFirstCopy.getText().equals(proposedFile))
		{
			proposedFile = KeyCopying.proposedFile(modelObject.getPurpose(), userHome);
			txtFirstCopy.setText(proposedFile);
		}
		tickTheProposedKeys();
	}

	private void tickTheProposedKeys()
	{
		modelObject.setChosen(
			KeyCopying.proposedKeys(modelObject.getPurpose(), modelObject.getKeys().keys()));
		keyTable.fireTableDataChanged();
	}

	private void onCopy()
	{
		KeyCopyTask task;
		try
		{
			task = KeyCopying.taskFor(modelObject, userHome);
		}
		catch (IllegalArgumentException refusal)
		{
			show(KeyCopying.notCopied(refusal.getMessage()));
			return;
		}
		Optional<CopyPassphrases> passphrases = questions.passphrases(this, task);
		if (passphrases.isEmpty())
		{
			show(KeyCopying.notCopied(ReleaseKeyMessages.getString("releasekey.sign.cancelled",
				"no passphrase was given")));
			return;
		}
		btnCopyKeys.setEnabled(false);
		show(new KeyReport(false, ReleaseKeyMessages.getString("releasekey.copy.running",
			"Copying the keys and trying the copy, this takes a few seconds"), ""));
		new CopyWorker(task, passphrases.get()).execute();
	}

	private void showFailure(final Throwable failure)
	{
		if (!(failure instanceof IOException))
		{
			LOGGER.log(Level.WARNING, "copying keys failed unexpectedly", failure);
		}
		show(KeyCopying.notCopied(KeyAnswerText.reasonOf(failure)));
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblCopyResult.setText(report.message());
		txtCopyDetails.setText(report.details());
		txtCopyDetails.setCaretPosition(0);
	}

	/** Shows what a copy is for in words */
	private static final class PurposeRenderer extends DefaultListCellRenderer
	{

		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object value,
			final int index, final boolean selected, final boolean focused)
		{
			return super.getListCellRendererComponent(list,
				value instanceof CopyPurpose purpose ? purpose.label() : value, index, selected,
				focused);
		}
	}

	/** The copying, off the event dispatch thread, with what the window held at the click */
	private final class CopyWorker extends SwingWorker<KeyReport, Void>
	{

		private final KeyCopyTask task;

		private final CopyPassphrases passphrases;

		private CopyWorker(final KeyCopyTask task, final CopyPassphrases passphrases)
		{
			this.task = task;
			this.passphrases = passphrases;
		}

		@Override
		protected KeyReport doInBackground() throws IOException
		{
			return KeyCopying.copy(task, passphrases, copier, trial);
		}

		@Override
		protected void done()
		{
			try
			{
				show(get());
			}
			catch (ExecutionException failed)
			{
				showFailure(failed.getCause());
			}
			catch (InterruptedException interrupted)
			{
				Thread.currentThread().interrupt();
				showFailure(interrupted);
			}
			finally
			{
				btnCopyKeys.setEnabled(true);
			}
		}
	}
}
