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
package io.github.astrapi69.mystic.crypt.panel.privatekey;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.security.KeyPair;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.util.logging.Level;

import javax.swing.*;
import javax.swing.event.DocumentEvent;

import io.github.astrapi69.awt.extension.AwtExtensions;
import io.github.astrapi69.crypt.api.algorithm.key.KeyPairGeneratorAlgorithm;
import io.github.astrapi69.crypt.api.key.KeySize;
import io.github.astrapi69.crypt.data.factory.KeyPairFactory;
import io.github.astrapi69.crypt.data.key.KeyModelExtensions;
import io.github.astrapi69.crypt.data.key.PrivateKeyExtensions;
import io.github.astrapi69.crypt.data.model.KeyModel;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteConfirmation;
import io.github.astrapi69.mystic.crypt.plugin.api.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.listener.document.DocumentListenerAdapter;
import io.github.astrapi69.swing.model.combobox.EnumComboBoxModel;
import io.github.astrapi69.swing.model.component.JMTextField;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;
import lombok.Getter;
import lombok.extern.java.Log;

@Log
@Getter
public class NewPrivateKeyPanel extends BasePanel<NewPrivateKeyModelBean>
{

	BtnSaveStateMachine btnSaveStateMachine;
	private javax.swing.JButton btnCancel;
	private javax.swing.JButton btnClear;
	private javax.swing.JButton btnDirectoryOfPrivateKey;
	private javax.swing.JButton btnGenerate;
	private javax.swing.JButton btnSave;
	private javax.swing.JComboBox<KeySize> cmbKeySize;
	private javax.swing.JLabel lblDirectoryOfPrivateKey;
	private javax.swing.JLabel lblFilenameOfPrivateKey;
	private javax.swing.JLabel lblKeySize;
	private javax.swing.JLabel lblPrivateKey;
	private javax.swing.JScrollPane scpPrivateKey;
	private javax.swing.JTextField txtDirectoryOfPrivateKey;
	private javax.swing.JTextField txtFilenameOfPrivateKey;
	private javax.swing.JTextArea txtPrivateKey;
	// ===
	// ===
	// ===
	private JFileChooser fileChooser;

	public NewPrivateKeyPanel()
	{
		this(BaseModel.of(NewPrivateKeyModelBean.builder().build()));
	}

	public NewPrivateKeyPanel(final IModel<NewPrivateKeyModelBean> model)
	{
		super(model);
	}

	/** Labels the components in the language of the run */
	private void showTexts()
	{
		btnGenerate.setText(Messages.getString("private.key.button.generate", "Generate key"));
		lblPrivateKey.setText(Messages.getString("private.key.label.private.key", "Private key"));
		lblKeySize.setText(Messages.getString("private.key.label.key.size", "Keysize"));
		btnClear.setText(Messages.getString("private.key.button.clear", "Clear key"));
		btnCancel.setText(Messages.getString("private.key.button.cancel", "Cancel"));
		btnSave.setText(Messages.getString("private.key.button.save", "Save private key"));
		lblFilenameOfPrivateKey
			.setText(Messages.getString("private.key.label.filename", "File name for private key"));
		lblDirectoryOfPrivateKey.setText(
			Messages.getString("private.key.label.directory", "Directory to save the private key"));
		btnDirectoryOfPrivateKey
			.setText(Messages.getString("private.key.button.browse", "Browse..."));
	}

	@Override
	protected void onInitializeComponents()
	{

		scpPrivateKey = new javax.swing.JScrollPane();
		txtPrivateKey = new javax.swing.JTextArea();
		cmbKeySize = new javax.swing.JComboBox<>();
		btnGenerate = new javax.swing.JButton();
		lblPrivateKey = new javax.swing.JLabel();
		lblKeySize = new javax.swing.JLabel();
		btnClear = new javax.swing.JButton();
		btnCancel = new javax.swing.JButton();
		btnSave = new javax.swing.JButton();
		lblFilenameOfPrivateKey = new javax.swing.JLabel();
		txtFilenameOfPrivateKey = new javax.swing.JTextField();
		lblDirectoryOfPrivateKey = new javax.swing.JLabel();
		txtDirectoryOfPrivateKey = new javax.swing.JTextField();
		btnDirectoryOfPrivateKey = new javax.swing.JButton();

		// stable component names for UI tests (AssertJ-Swing lookups by name)
		txtPrivateKey.setName("txtPrivateKey");
		cmbKeySize.setName("cmbKeySize");
		btnGenerate.setName("btnGenerate");
		btnClear.setName("btnClear");
		btnCancel.setName("btnCancel");
		btnSave.setName("btnSave");
		txtFilenameOfPrivateKey.setName("txtFilenameOfPrivateKey");
		txtDirectoryOfPrivateKey.setName("txtDirectoryOfPrivateKey");
		btnDirectoryOfPrivateKey.setName("btnDirectoryOfPrivateKey");

		txtPrivateKey.setColumns(20);
		txtPrivateKey.setRows(5);
		scpPrivateKey.setViewportView(txtPrivateKey);
		txtPrivateKey.getAccessibleContext().setAccessibleDescription("");

		showTexts();

		cmbKeySize.setToolTipText(Messages.getString("private.key.tooltip.key.size",
			"the size of the RSA key to generate"));
		btnGenerate.setToolTipText(Messages.getString("private.key.tooltip.generate.button",
			"generates a new private key of the chosen size"));
		btnClear.setToolTipText(Messages.getString("private.key.tooltip.clear.button",
			"clears the generated key and the file name and directory chosen for it"));
		txtDirectoryOfPrivateKey.setToolTipText(Messages.getString("private.key.tooltip.directory",
			"the folder the private key is saved in"));
		btnDirectoryOfPrivateKey
			.setToolTipText(Messages.getString("private.key.tooltip.browse.directory.button",
				"choose the folder to save the private key in"));
		btnSave.setToolTipText(Messages.getString("private.key.tooltip.save.button",
			"writes the generated key to the file above - disabled until a key was generated and a file name was typed"));
		// ===
		// ===
		// ===
		NewPrivateKeyModelBean modelObject = getModelObject();
		btnSaveStateMachine = BtnSaveStateMachine.builder().component(btnSave)
			.modelObject(modelObject).build();

		txtFilenameOfPrivateKey = new JMTextField();
		// the field is re-created here, so the test-lookup name must be (re)assigned afterwards
		txtFilenameOfPrivateKey.setName("txtFilenameOfPrivateKey");
		txtFilenameOfPrivateKey.setToolTipText(Messages.getString("private.key.tooltip.filename",
			"the file name the private key is saved as"));
		((JMTextField)txtFilenameOfPrivateKey).setPropertyModel(LambdaModel
			.of(modelObject::getFilenameOfPrivateKey, modelObject::setFilenameOfPrivateKey));
		txtFilenameOfPrivateKey.getDocument().addDocumentListener(new DocumentListenerAdapter()
		{
			@Override
			public void onDocumentChanged(DocumentEvent documentEvent)
			{
				String text = txtFilenameOfPrivateKey.getText();
				modelObject.setFilenameOfPrivateKey(text);
				btnSaveStateMachine.onChangeFilename();
			}
		});
		cmbKeySize.setModel(new EnumComboBoxModel<>(KeySize.class, modelObject.getKeySize()));
		cmbKeySize.addActionListener(this::onChangeKeySize);

		txtDirectoryOfPrivateKey.setEnabled(false);

		btnGenerate.addActionListener(this::onGenerate);
		btnClear.addActionListener(this::onClear);

		btnSave.addActionListener(this::onSave);
		btnSave.setEnabled(false);

		btnCancel.addActionListener(this::onCancel);
		btnDirectoryOfPrivateKey.addActionListener(this::onSelectedDirectoryOfPrivateKey);

		File configurationDirectory = MysticCryptApplicationFrame.getInstance()
			.getConfigurationDirectory();
		fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser(configurationDirectory));
		fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		txtDirectoryOfPrivateKey.setText(configurationDirectory.getAbsolutePath());
		getModelObject().setPrivateKeyDirectory(configurationDirectory);
	}

	protected void onSelectedDirectoryOfPrivateKey(ActionEvent actionEvent)
	{
		final int returnVal = fileChooser.showSaveDialog(NewPrivateKeyPanel.this);
		if (returnVal == JFileChooser.APPROVE_OPTION)
		{
			final File privateKeyDirectory = fileChooser.getSelectedFile();
			getModelObject().setPrivateKeyDirectory(privateKeyDirectory);
			getTxtDirectoryOfPrivateKey().setText(privateKeyDirectory.getAbsolutePath());
			btnSaveStateMachine.onChangeDirectory();
		}
	}

	protected void onCancel(ActionEvent actionEvent)
	{
	}

	/**
	 * Writes the generated key to the named file and closes the dialog. A file that is there is
	 * replaced only after a yes; without one nothing is written and the dialog stays open, so the
	 * key can be saved under another name
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onSave(ActionEvent actionEvent)
	{
		File privateKeyFile = new File(getModelObject().getPrivateKeyDirectory(),
			getTxtFilenameOfPrivateKey().getText());
		if (!OverwriteConfirmation.allowsWriting(this, privateKeyFile, DataClass.PRIVATE_KEY))
		{
			return;
		}
		writeTheKeyTo(privateKeyFile);
		if (AwtExtensions.getRootJDialog(this)instanceof JDialog dialog)
		{
			dialog.dispose();
		}
		onKeyFileWritten();
	}

	private void writeTheKeyTo(final File privateKeyFile)
	{
		getModelObject().setPrivateKeyFile(privateKeyFile);
		KeyModel privateKeyInfo = getModelObject().getPrivateKeyInfo();
		RuntimeExceptionDecorator
			.decorate(() -> PrivateKeyFile.write(privateKeyInfo, privateKeyFile));
	}

	/**
	 * Callback method that can be overwritten to use the key file once it is written
	 */
	protected void onKeyFileWritten()
	{
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on generate.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onGenerate(final ActionEvent actionEvent)
	{
		final KeySize selected = (KeySize)getCmbKeySize().getSelectedItem();
		getTxtPrivateKey()
			.setText(Messages.getString("private.key.generating", "Generating private key..."));
		try
		{
			final KeyPair keyPair = KeyPairFactory.newKeyPair(KeyPairGeneratorAlgorithm.RSA,
				selected.getKeySize());

			getModelObject().setPrivateKeyInfo(KeyModelExtensions.toKeyModel(keyPair.getPrivate()));

			final String privateKeyFormat = PrivateKeyExtensions
				.toPemFormat(KeyModelExtensions.toPrivateKey(getModelObject().getPrivateKeyInfo()));


			getTxtPrivateKey().setText("");
			getTxtPrivateKey().setText(privateKeyFormat);
			btnSaveStateMachine.onGenerate();
		}
		catch (final NoSuchAlgorithmException | NoSuchProviderException | IOException exception)
		{
			OwnedDialogs.tell(this,
				String.format(Messages.getString("private.key.generate.failed.message",
					"The private key could not be generated: %1$s"), exception.getMessage()),
				Messages.getString("private.key.generate.failed.title", "No private key"),
				JOptionPane.ERROR_MESSAGE);
			log.log(Level.SEVERE, exception.getLocalizedMessage(), exception);
		}
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on clear.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	protected void onClear(final ActionEvent actionEvent)
	{
		getCmbKeySize().setSelectedItem(KeySize.KEYSIZE_2048);
		getTxtPrivateKey().setText("");
		getTxtDirectoryOfPrivateKey().setText("");
		getTxtFilenameOfPrivateKey().setText("");
		getModelObject().setKeySize(KeySize.KEYSIZE_2048);
		getModelObject().setFilenameOfPrivateKey("");
		getModelObject().setPrivateKeyDirectory(null);
		getModelObject().setPrivateKeyFile(null);
		btnSaveStateMachine.onClear();
	}

	/**
	 * Callback method that can be overwritten to provide specific action for the on change key
	 * size.
	 *
	 * @param actionEvent
	 *            the action event
	 */
	@SuppressWarnings("unchecked")
	protected void onChangeKeySize(final ActionEvent actionEvent)
	{
		final JComboBox<String> cb = (JComboBox<String>)actionEvent.getSource();
		final KeySize selected = (KeySize)cb.getSelectedItem();
		getModelObject().setKeySize(selected);
		btnSaveStateMachine.onChangeKeySize();
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeGroupLayout();
	}

	protected void onInitializeGroupLayout()
	{

		javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
		this.setLayout(layout);
		layout.setHorizontalGroup(
			layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addGroup(layout
				.createSequentialGroup().addContainerGap().addGroup(layout
					.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING).addGroup(layout
						.createSequentialGroup().addGroup(layout
							.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
							.addComponent(btnClear, javax.swing.GroupLayout.DEFAULT_SIZE,
								javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
							.addComponent(btnGenerate, javax.swing.GroupLayout.DEFAULT_SIZE, 240,
								Short.MAX_VALUE)
							.addComponent(cmbKeySize, 0, javax.swing.GroupLayout.DEFAULT_SIZE,
								Short.MAX_VALUE))
						.addGap(0, 0, Short.MAX_VALUE))
					.addGroup(layout.createSequentialGroup()
						.addGroup(
							layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
								.addComponent(lblFilenameOfPrivateKey,
									javax.swing.GroupLayout.PREFERRED_SIZE, 240,
									javax.swing.GroupLayout.PREFERRED_SIZE)
								.addComponent(lblDirectoryOfPrivateKey,
									javax.swing.GroupLayout.PREFERRED_SIZE, 240,
									javax.swing.GroupLayout.PREFERRED_SIZE)
								.addComponent(lblKeySize, javax.swing.GroupLayout.PREFERRED_SIZE,
									240, javax.swing.GroupLayout.PREFERRED_SIZE))
						.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED,
							javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
				.addGroup(layout
					.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
					.addComponent(txtFilenameOfPrivateKey, 0, 0, Short.MAX_VALUE)
					.addComponent(lblPrivateKey, javax.swing.GroupLayout.PREFERRED_SIZE, 147,
						javax.swing.GroupLayout.PREFERRED_SIZE)
					.addComponent(scpPrivateKey)
					.addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
						layout.createSequentialGroup().addGroup(layout
							.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
							.addComponent(txtDirectoryOfPrivateKey, 0, 0, Short.MAX_VALUE)
							.addGroup(layout.createSequentialGroup()
								.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED,
									273, Short.MAX_VALUE)
								.addComponent(btnSave, javax.swing.GroupLayout.PREFERRED_SIZE, 190,
									javax.swing.GroupLayout.PREFERRED_SIZE)))
							.addGap(18, 18, 18)
							.addGroup(layout
								.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING,
									false)
								.addComponent(btnCancel, javax.swing.GroupLayout.DEFAULT_SIZE, 185,
									Short.MAX_VALUE)
								.addComponent(btnDirectoryOfPrivateKey,
									javax.swing.GroupLayout.DEFAULT_SIZE,
									javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
				.addGap(20, 20, 20)));
		layout
			.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
				.addGroup(layout.createSequentialGroup().addGap(26, 26, 26)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(lblPrivateKey, javax.swing.GroupLayout.PREFERRED_SIZE, 29,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(lblKeySize, javax.swing.GroupLayout.PREFERRED_SIZE, 29,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
						.addGroup(layout.createSequentialGroup()
							.addComponent(cmbKeySize, javax.swing.GroupLayout.PREFERRED_SIZE, 43,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addGap(18, 18, 18)
							.addComponent(btnGenerate, javax.swing.GroupLayout.PREFERRED_SIZE, 41,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
							.addComponent(btnClear, javax.swing.GroupLayout.PREFERRED_SIZE, 41,
								javax.swing.GroupLayout.PREFERRED_SIZE))
						.addComponent(scpPrivateKey, javax.swing.GroupLayout.PREFERRED_SIZE, 265,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addGap(19, 19, 19)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(
							txtFilenameOfPrivateKey, javax.swing.GroupLayout.PREFERRED_SIZE, 41,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(
							lblFilenameOfPrivateKey, javax.swing.GroupLayout.PREFERRED_SIZE, 36,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
					.addGroup(layout
						.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
						.addComponent(btnDirectoryOfPrivateKey,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
						.addGroup(
							layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
								.addComponent(lblDirectoryOfPrivateKey,
									javax.swing.GroupLayout.PREFERRED_SIZE, 36,
									javax.swing.GroupLayout.PREFERRED_SIZE)
								.addComponent(txtDirectoryOfPrivateKey,
									javax.swing.GroupLayout.PREFERRED_SIZE, 45,
									javax.swing.GroupLayout.PREFERRED_SIZE)))
					.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 35,
						Short.MAX_VALUE)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(btnCancel, javax.swing.GroupLayout.PREFERRED_SIZE, 41,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(btnSave, javax.swing.GroupLayout.PREFERRED_SIZE, 41,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addContainerGap()));
	}

}
