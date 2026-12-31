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
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMTextArea;
import io.github.astrapi69.swing.model.component.JMTextField;

/**
 * The window that makes a new signing subkey for a release key (#642, step 3 of the release-key
 * steps): the primary key is read from its offline copy, and the subkey is written into a file of
 * its own. A protected process of the application works with the keys; the passphrase is asked for
 * at the click and stays in no field
 */
public class NewSubkeyPanel extends JPanel
{

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = Logger.getLogger(NewSubkeyPanel.class.getName());

	/** The label of a text area stands at its top */
	private static final String LABEL_OF_AN_AREA = "aligny top";

	/** Everything this window holds; every component below writes into it */
	private final transient NewSubkeyPanelModel modelObject = new NewSubkeyPanelModel();

	/** Makes the subkey */
	private final transient OpenPgpKeyMaintenance keyMaintenance;

	/** Asks for the passphrase */
	private final transient SubkeyQuestions questions;

	/** What was last proposed as the new file, which is replaced as long as nobody changed it */
	private String proposedFile = "";

	private final JMTextField txtSubkeyHome = new JMTextField(40);
	private final JMComboBox<SigningKey, ComboBoxModel<SigningKey>> cmbPrimaryKey = new JMComboBox<>();
	private final JLabel lblPrimaryKeys = TextAsWritten.label(" ");
	private final JMTextField txtPrimaryKeyFile = new JMTextField(40);
	private final JMComboBox<Algorithm, ComboBoxModel<Algorithm>> cmbSubkeyAlgorithm = new JMComboBox<>();
	private final JMTextField txtSubkeyExpires = new JMTextField(12);
	private final JMTextField txtSubkeyFile = new JMTextField(40);
	private final JLabel lblSubkeyResult = TextAsWritten.label(" ");
	private final JMTextArea txtSubkeyDetails = new JMTextArea(5, 40);

	/** Held as a field, because it is off while the subkey is made */
	private final JButton btnMakeSubkey = ReleaseKeyForms.button("btnMakeSubkey",
		ReleaseKeyMessages.getString("releasekey.subkey.button.make", "Make the Subkey"),
		event -> onMake(), ReleaseKeyMessages.getString("releasekey.subkey.tooltip.make",
			"asks for the passphrase of the primary key and writes the new subkey"));

	/**
	 * Builds the window, which makes the subkey in the hardened process of the application, and
	 * reads the configured home
	 */
	public NewSubkeyPanel()
	{
		this(HostKeyMaintenance.current(), new SubkeyDialogs());
	}

	/**
	 * Builds the window and reads the configured home
	 *
	 * @param keyMaintenance
	 *            makes the subkey
	 * @param questions
	 *            asks what the window has to know at the click
	 */
	NewSubkeyPanel(final OpenPgpKeyMaintenance keyMaintenance, final SubkeyQuestions questions)
	{
		super(ToolForm.newLayout());
		this.keyMaintenance = keyMaintenance;
		this.questions = questions;
		modelObject.setGnuPgHomePath(ReleaseKeySettingsContribution.gnuPgHome().toString());
		modelObject.setExpires(today().plusYears(SubkeyMaking.YEARS_VALID).toString());
		describeComponents();
		bindComponents();
		layoutComponents();
		onReadKeys();
	}

	private static LocalDate today()
	{
		return LocalDate.now(ZoneOffset.UTC);
	}

	/**
	 * Gets what the window holds
	 *
	 * @return the model the components are bound to
	 */
	public NewSubkeyPanelModel getModelObject()
	{
		return modelObject;
	}

	private void describeComponents()
	{
		describeTheReleaseKey();
		describeTheSubkey();
		describeTheAnswer();
	}

	private void describeTheReleaseKey()
	{
		txtSubkeyHome.setName("txtSubkeyHome");
		txtSubkeyHome.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.home",
			"the GnuPG home that knows the release key, for example ~/.gnupg; it is read, never "
				+ "changed"));
		cmbPrimaryKey.setName("cmbPrimaryKey");
		cmbPrimaryKey.setRenderer(TextAsWritten.on(new KeyChoiceRenderer()));
		cmbPrimaryKey.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.key",
			"the primary keys of the home; their secret part may be offline"));
		lblPrimaryKeys.setName("lblPrimaryKeys");
		txtPrimaryKeyFile.setName("txtPrimaryKeyFile");
		txtPrimaryKeyFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.primary.file",
				"the copy with the secret part of the primary key, on the offline medium; it is "
					+ "read, never changed"));
	}

	private void describeTheSubkey()
	{
		cmbSubkeyAlgorithm.setName("cmbSubkeyAlgorithm");
		cmbSubkeyAlgorithm.setModel(new EnumComboBoxModel<>(Algorithm.class, Algorithm.RSA4096));
		cmbSubkeyAlgorithm.setRenderer(new AlgorithmRenderer());
		cmbSubkeyAlgorithm
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.algorithm",
				"rsa4096 is read by every OpenPGP program; ed25519 makes short signatures"));
		txtSubkeyExpires.setName("txtSubkeyExpires");
		txtSubkeyExpires
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.expires",
				"the day the subkey expires, at 00:00 UTC, as year-month-day"));
		txtSubkeyFile.setName("txtSubkeyFile");
		txtSubkeyFile
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.new.file",
				"the new file for the subkey, readable for you alone; a file that is there is "
					+ "never overwritten"));
	}

	private void describeTheAnswer()
	{
		lblSubkeyResult.setName("lblSubkeyResult");
		lblSubkeyResult.setFont(lblSubkeyResult.getFont().deriveFont(Font.BOLD));
		txtSubkeyDetails.setName("txtSubkeyDetails");
		txtSubkeyDetails.setEditable(false);
		txtSubkeyDetails.setLineWrap(true);
		txtSubkeyDetails.setWrapStyleWord(true);
		txtSubkeyDetails
			.setToolTipText(ReleaseKeyMessages.getString("releasekey.subkey.tooltip.details",
				"which subkey was made, or why none was, and what you should know beside it"));
	}

	private void bindComponents()
	{
		txtSubkeyHome.setPropertyModel(
			LambdaModel.of(modelObject::getGnuPgHomePath, modelObject::setGnuPgHomePath));
		cmbPrimaryKey.setPropertyModel(
			LambdaModel.of(modelObject::getPrimaryKey, modelObject::setPrimaryKey));
		txtPrimaryKeyFile.setPropertyModel(
			LambdaModel.of(modelObject::getPrimaryKeyFile, modelObject::setPrimaryKeyFile));
		cmbSubkeyAlgorithm
			.setPropertyModel(LambdaModel.of(modelObject::getAlgorithm, modelObject::setAlgorithm));
		txtSubkeyExpires
			.setPropertyModel(LambdaModel.of(modelObject::getExpires, modelObject::setExpires));
		txtSubkeyFile.setPropertyModel(
			LambdaModel.of(modelObject::getSubkeyFile, modelObject::setSubkeyFile));
		txtPrimaryKeyFile.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(final DocumentEvent event)
			{
				proposeTheNewFile();
			}

			@Override
			public void removeUpdate(final DocumentEvent event)
			{
				proposeTheNewFile();
			}

			@Override
			public void changedUpdate(final DocumentEvent event)
			{
				proposeTheNewFile();
			}
		});
	}

	private void layoutComponents()
	{
		ToolForm.sized(txtSubkeyHome);
		ToolForm.sized(txtPrimaryKeyFile);
		ToolForm.sized(txtSubkeyExpires);
		ToolForm.sized(txtSubkeyFile);
		add(ToolForm.intro(ReleaseKeyMessages.getString("releasekey.subkey.intro",
			"Makes a new subkey that signs and binds it to the primary key. The subkey goes into a "
				+ "file of its own, which gpg --import takes; the file of the primary key and "
				+ "every GnuPG home stay as they are. A process of its own works with the keys, "
				+ "protected against other programs as far as the system allows.")),
			ToolForm.INTRO_ROW);
		layoutTheReleaseKey();
		layoutTheSubkey();
		add(ToolForm.buttons(btnMakeSubkey), ToolForm.BUTTON_ROW);
		add(lblSubkeyResult, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.sign.label.details", "Details:")),
			LABEL_OF_AN_AREA);
		add(ToolForm.scrolled(txtSubkeyDetails), ToolForm.KEY_AREA);
	}

	private void layoutTheReleaseKey()
	{
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.label.home", "GnuPG home:")));
		add(txtSubkeyHome, ToolForm.FIELD + ", split 3");
		add(ReleaseKeyForms.button("btnBrowseSubkeyHome", "...", event -> onBrowseHome(),
			ReleaseKeyMessages.getString("releasekey.tooltip.browse", "choose the GnuPG home")));
		add(ReleaseKeyForms.button("btnReadPrimaryKeys",
			ReleaseKeyMessages.getString("releasekey.button.read", "Read"), event -> onReadKeys(),
			ReleaseKeyMessages.getString("releasekey.subkey.tooltip.read",
				"reads the primary keys of the GnuPG home again")));
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.label.release.key", "Release key:")));
		add(cmbPrimaryKey, ToolForm.FIELD);
		add(lblPrimaryKeys, ToolForm.RESULT_LINE);
		add(new JLabel(ReleaseKeyMessages.getString("releasekey.subkey.label.primary.file",
			"File of the primary key:")));
		add(txtPrimaryKeyFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowsePrimaryKeyFile", "...",
			event -> onBrowsePrimaryKeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.tooltip.browse.primary",
				"choose the copy of the primary key on the offline medium")));
	}

	private void layoutTheSubkey()
	{
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.algorithm", "Algorithm:")));
		add(cmbSubkeyAlgorithm, ToolForm.FIELD);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.expires", "Expires:")));
		add(txtSubkeyExpires, ToolForm.FIELD);
		add(new JLabel(
			ReleaseKeyMessages.getString("releasekey.subkey.label.new.file", "New file:")));
		add(txtSubkeyFile, ToolForm.FIELD + ", split 2");
		add(ReleaseKeyForms.button("btnBrowseSubkeyFile", "...", event -> onBrowseSubkeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.tooltip.browse.new",
				"choose where the subkey is written")));
	}

	/** Proposes the new file beside the primary key's, unless the user named another one */
	private void proposeTheNewFile()
	{
		if (txtSubkeyFile.getText().equals(proposedFile))
		{
			proposedFile = SubkeyMaking.proposedFileFor(txtPrimaryKeyFile.getText());
			txtSubkeyFile.setText(proposedFile);
		}
	}

	private void onBrowseHome()
	{
		String before = modelObject.getGnuPgHomePath();
		ReleaseKeyForms.chooseGnuPgHome(this, txtSubkeyHome);
		if (!modelObject.getGnuPgHomePath().equals(before))
		{
			onReadKeys();
		}
	}

	private void onBrowsePrimaryKeyFile()
	{
		JFileChooser chooser = chooserAt(modelObject.getPrimaryKeyFile(), ReleaseKeyMessages
			.getString("releasekey.subkey.chooser.primary", "File of the primary key"));
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtPrimaryKeyFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private void onBrowseSubkeyFile()
	{
		JFileChooser chooser = chooserAt(modelObject.getSubkeyFile(),
			ReleaseKeyMessages.getString("releasekey.subkey.chooser.new", "New file"));
		if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION)
		{
			txtSubkeyFile.setText(chooser.getSelectedFile().getAbsolutePath());
		}
	}

	private static JFileChooser chooserAt(final String named, final String title)
	{
		JFileChooser chooser = TextAsWritten.inTheNamesOf(new JFileChooser());
		chooser.setDialogTitle(title);
		if (!named.isBlank())
		{
			chooser.setSelectedFile(new File(named));
		}
		return chooser;
	}

	/** Reads the primary keys of the home and starts with the one that is preferred, if any */
	private void onReadKeys()
	{
		PrimaryKeys primaryKeys = PrimaryKeys.in(
			ReleaseKeySettingsContribution.homeOf(modelObject.getGnuPgHomePath()),
			ReleaseKeySettingsContribution.releaseKey());
		modelObject.setPrimaryKeys(primaryKeys);
		cmbPrimaryKey
			.setModel(new DefaultComboBoxModel<>(primaryKeys.keys().toArray(SigningKey[]::new)));
		cmbPrimaryKey.setSelectedItem(primaryKeys.preferred());
		modelObject.setPrimaryKey(primaryKeys.preferred());
		lblPrimaryKeys.setText(primaryKeys.message());
	}

	private void onMake()
	{
		OpenPgpSubkeyRequest request;
		try
		{
			request = SubkeyMaking.requestFor(modelObject, today());
		}
		catch (IllegalArgumentException refusal)
		{
			show(SubkeyMaking.notMade(refusal.getMessage()));
			return;
		}
		Optional<char[]> passphrase = questions.passphrase(this, request);
		if (passphrase.isEmpty())
		{
			show(SubkeyMaking.notMade(ReleaseKeyMessages.getString("releasekey.sign.cancelled",
				"no passphrase was given")));
			return;
		}
		btnMakeSubkey.setEnabled(false);
		show(new KeyReport(false, ReleaseKeyMessages.getString("releasekey.subkey.running",
			"Making the subkey, this takes a few seconds"), ""));
		new SubkeyWorker(request, passphrase.get()).execute();
	}

	private void showFailure(final Throwable failure)
	{
		if (!(failure instanceof IOException))
		{
			LOGGER.log(Level.WARNING, "making a subkey failed unexpectedly", failure);
		}
		show(SubkeyMaking.notMade(KeyAnswerText.reasonOf(failure)));
	}

	/** Keeps the report in the model and shows it below the form */
	private void show(final KeyReport report)
	{
		modelObject.setReport(report);
		lblSubkeyResult.setText(report.message());
		txtSubkeyDetails.setText(report.details());
		txtSubkeyDetails.setCaretPosition(0);
	}

	/** Shows an algorithm in the words of gpg and of the command line */
	private static final class AlgorithmRenderer extends DefaultListCellRenderer
	{

		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(final JList<?> list, final Object algorithm,
			final int index, final boolean selected, final boolean focused)
		{
			return super.getListCellRendererComponent(list,
				String.valueOf(algorithm).toLowerCase(Locale.ROOT), index, selected, focused);
		}
	}

	/** The making, off the event dispatch thread, with what the window held at the click */
	private final class SubkeyWorker extends SwingWorker<KeyReport, Void>
	{

		private final OpenPgpSubkeyRequest request;
		private final char[] passphrase;

		private SubkeyWorker(final OpenPgpSubkeyRequest request, final char[] passphrase)
		{
			this.request = request;
			this.passphrase = passphrase;
		}

		@Override
		protected KeyReport doInBackground() throws IOException
		{
			return SubkeyMaking.make(request, passphrase, keyMaintenance);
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
				btnMakeSubkey.setEnabled(true);
			}
		}
	}
}
