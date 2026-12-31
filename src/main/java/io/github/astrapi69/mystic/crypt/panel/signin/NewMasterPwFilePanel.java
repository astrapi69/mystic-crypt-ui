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
package io.github.astrapi69.mystic.crypt.panel.signin;

import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.File;
import java.net.URI;
import java.net.URL;

import javax.swing.*;
import javax.swing.event.DocumentEvent;

import org.apache.commons.lang3.StringUtils;

import io.github.astrapi69.browser.BrowserControlExtensions;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.lock.SecretComparison;
import io.github.astrapi69.mystic.crypt.panel.privatekey.NewPrivateKeyFileDialog;
import io.github.astrapi69.mystic.crypt.panel.privatekey.NewPrivateKeyModelBean;
import io.github.astrapi69.mystic.crypt.panel.pw.GeneratePasswordDialog;
import io.github.astrapi69.mystic.crypt.panel.pw.GeneratePasswordModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.button.state.ok.BtnOkComponentStateEnum;
import io.github.astrapi69.mystic.crypt.panel.signin.button.state.ok.BtnOkStateMachine;
import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteConfirmation;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.ui.form.ColumnWidth;
import io.github.astrapi69.mystic.crypt.ui.screen.FailedWriteDialog;
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.mystic.crypt.write.GuardedCreate;
import io.github.astrapi69.net.url.URLExtensions;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.dialog.help.HelpDialog;
import io.github.astrapi69.swing.listener.document.DocumentListenerAdapter;
import io.github.astrapi69.swing.model.combobox.GenericMutableComboBoxModel;
import io.github.astrapi69.swing.model.component.JMTextField;
import io.github.astrapi69.swing.panel.help.HelpModelBean;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class NewMasterPwFilePanel extends BasePanel<MasterPwFileModelBean>
{

	private javax.swing.JButton btnApplicationFileChooser;
	private javax.swing.JButton btnCancel;
	private javax.swing.JButton btnCreateKeyFile;
	private javax.swing.JButton btnGeneratePw;
	private javax.swing.JButton btnHelp;
	private javax.swing.JButton btnKeyFileChooser;
	private javax.swing.JButton btnMasterPw;
	private javax.swing.JButton btnOk;
	private javax.swing.JCheckBox cbxKeyFile;
	private javax.swing.JCheckBox cbxMasterPw;
	private javax.swing.JComboBox<String> cmbKeyFile;
	private javax.swing.JLabel lblApplicationFile;
	private javax.swing.JLabel lblImageHeader;
	private javax.swing.JLabel lblRepeatPw;
	private javax.swing.JTextField txtApplicationFile;
	private javax.swing.JPasswordField txtMasterPw;
	private javax.swing.JPasswordField txtRepeatPw;
	// ===
	// ===
	// ===
	JFileChooser keyFileChooser;
	GenericMutableComboBoxModel<String> cmbKeyFileModel;
	BtnOkStateMachine btnOkStateMachine;

	/** Says why a key file is not taken for a database with a master password (#943) */
	private KeyFileFormatNotice keyFileFormatNotice;

	/** The client property FlatLaf draws a field's outline from, and its value for a mistake */
	static final String OUTLINE = "JComponent.outline";

	private static final String OUTLINE_ERROR = "error";
	IModel<GeneratePasswordModelBean> passwordModel;
	NewPrivateKeyModelBean privateKeyModelBean;

	/**
	 * Creates new form NewMasterPwFileFormPanel
	 */
	public NewMasterPwFilePanel()
	{
		this(BaseModel.of(MasterPwFileModelBean.builder().minPasswordLength(6).withKeyFile(false)
			.withMasterPw(false).showMasterPw(false).build()));
	}

	/**
	 * Instantiates a new {@link MasterPwWithApplicationFilePanel}
	 *
	 * @param model
	 *            the model
	 */
	public NewMasterPwFilePanel(final IModel<MasterPwFileModelBean> model)
	{
		super(model);
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeGroupLayout();
	}

	/** Labels the components in the language of the run */
	private void showTexts()
	{
		btnKeyFileChooser
			.setText(Messages.getString("signin.create.button.browse.key.file", "Browse.."));
		btnHelp.setText(Messages.getString("signin.button.help", "Help"));
		btnOk.setText(Messages.getString("signin.button.ok", "OK"));
		btnCancel.setText(Messages.getString("signin.button.cancel", "Cancel"));
		lblImageHeader.setText(Messages.getString("signin.create.header", "Create Master Key"));
		cbxMasterPw.setText(Messages.getString("signin.label.master.password", "Master Password:"));
		cbxKeyFile.setText(Messages.getString("signin.label.key.file", "Key File:"));
		lblRepeatPw
			.setText(Messages.getString("signin.create.label.repeat.password", "Repeat Password:"));
		btnCreateKeyFile.setText(
			Messages.getString("signin.create.button.create.key.file", "Create key file..."));
		lblApplicationFile
			.setText(Messages.getString("signin.label.application.file", "Application File"));
		btnApplicationFileChooser.setText(Messages.getString("signin.button.browse", "Browse..."));
		btnGeneratePw.setText(Messages.getString("signin.create.button.generate", "Generate"));
	}

	@Override
	protected void onInitializeComponents()
	{
		btnKeyFileChooser = new javax.swing.JButton();
		btnHelp = new javax.swing.JButton();
		btnOk = new javax.swing.JButton();
		btnCancel = new javax.swing.JButton();
		lblImageHeader = new javax.swing.JLabel();
		cbxMasterPw = new javax.swing.JCheckBox();
		cbxKeyFile = new javax.swing.JCheckBox();
		txtRepeatPw = new javax.swing.JPasswordField();
		btnMasterPw = new javax.swing.JButton();
		cmbKeyFile = new javax.swing.JComboBox<>();
		lblRepeatPw = new javax.swing.JLabel();
		txtMasterPw = new javax.swing.JPasswordField();
		btnCreateKeyFile = new javax.swing.JButton();
		lblApplicationFile = new javax.swing.JLabel();
		txtApplicationFile = new javax.swing.JTextField();
		btnApplicationFileChooser = new javax.swing.JButton();
		btnGeneratePw = new javax.swing.JButton();

		showTexts();

		txtRepeatPw.setText("");

		btnMasterPw.setText("***");

		txtMasterPw.setText("");

		// stable component names for UI tests (AssertJ-Swing lookups by name)
		btnKeyFileChooser.setName("btnKeyFileChooser");
		btnHelp.setName("btnHelp");
		btnOk.setName("btnOk");
		btnCancel.setName("btnCancel");
		cbxMasterPw.setName("cbxMasterPw");
		cbxKeyFile.setName("cbxKeyFile");
		txtRepeatPw.setName("txtRepeatPw");
		btnMasterPw.setName("btnMasterPw");
		txtMasterPw.setName("txtMasterPw");
		btnCreateKeyFile.setName("btnCreateKeyFile");
		btnApplicationFileChooser.setName("btnApplicationFileChooser");
		btnGeneratePw.setName("btnGeneratePw");
		cmbKeyFile.setName("cmbKeyFile");
		// ===
		// ===
		// ===
		setPreferredSize(new java.awt.Dimension(840, 520));
		// allow JPasswordField to copy or cut
		txtMasterPw.putClientProperty("JPasswordField.cutCopyAllowed", true);
		txtRepeatPw.putClientProperty("JPasswordField.cutCopyAllowed", true);

		cbxMasterPw.addActionListener(this::onCheckMasterPw);
		cbxKeyFile.addActionListener(this::onCheckKeyFile);
		btnOk.addActionListener(this::onOkPressed);
		btnCancel.addActionListener(this::onCancel);
		final MasterPwFileModelBean modelObject = getModelObject();
		btnOkStateMachine = BtnOkStateMachine.builder().component(btnOk).modelObject(modelObject)
			.repeatRequired(true).writesTheApplicationFile(true)
			.currentState(BtnOkComponentStateEnum.DISABLED).build();
		txtMasterPw.setEnabled(false);
		txtMasterPw.getDocument().addDocumentListener(new DocumentListenerAdapter()
		{
			@Override
			public void onDocumentChanged(DocumentEvent documentEvent)
			{
				char[] password = txtMasterPw.getPassword();
				modelObject.setMasterPw(password);
				btnOkStateMachine.onChangeMasterPasswordLength(btnOkStateMachine);
				showWhetherTheRepeatMatches(false);
			}
		});
		txtRepeatPw.getDocument().addDocumentListener(new DocumentListenerAdapter()
		{
			@Override
			public void onDocumentChanged(DocumentEvent documentEvent)
			{
				modelObject.setRepeatPw(txtRepeatPw.getPassword());
				btnOkStateMachine.onChangeMasterPasswordLength(btnOkStateMachine);
				showWhetherTheRepeatMatches(false);
			}
		});
		txtRepeatPw.addFocusListener(new FocusAdapter()
		{
			@Override
			public void focusLost(final FocusEvent focusEvent)
			{
				showWhetherTheRepeatMatches(true);
			}
		});
		btnMasterPw.addActionListener(this::onShowMasterPw);

		cmbKeyFileModel = new GenericMutableComboBoxModel<String>(modelObject.getKeyFilePaths());
		cmbKeyFile.setModel(cmbKeyFileModel);
		IModel<String> selectedApplicationFilePathModel = LambdaModel.of(
			getModelObject()::getSelectedApplicationFilePath,
			getModelObject()::setSelectedApplicationFilePath);
		txtApplicationFile = new JMTextField();
		((JMTextField)txtApplicationFile).setPropertyModel(selectedApplicationFilePathModel);
		txtApplicationFile.setName("txtApplicationFile");
		txtApplicationFile.setEnabled(false);
		btnApplicationFileChooser.addActionListener(this::onApplicationFileChooser);
		btnKeyFileChooser.addActionListener(this::onKeyFileChooser);

		File configDir = MysticCryptApplicationFrame.getInstance().getConfigurationDirectory();
		keyFileChooser = TextAsWritten.inTheNamesOf(new JFileChooser(configDir));

		cmbKeyFileModel = new GenericMutableComboBoxModel<>(modelObject.getKeyFilePaths(),
			modelObject.getSelectedKeyFilePath());
		cmbKeyFile.setModel(cmbKeyFileModel);
		cmbKeyFile.addActionListener(this::onChangeCmbKeyFile);

		btnGeneratePw.addActionListener(this::onGeneratePassword);

		btnCreateKeyFile.addActionListener(this::onCreateKeyFile);
		btnHelp.addActionListener(this::onHelp);

		toggleMasterPwComponents();
		toggleKeyFileComponents();

		cbxMasterPw.setToolTipText(Messages.getString("signin.tooltip.master.password.checkbox",
			"unlock using a master password"));
		cbxKeyFile.setToolTipText(
			Messages.getString("signin.tooltip.key.file.checkbox", "unlock using a key file"));
		txtMasterPw.setToolTipText(
			Messages.getString("signin.tooltip.master.password", "the master password"));
		txtRepeatPw.setToolTipText(Messages.getString("signin.tooltip.repeat.password",
			"repeat the master password, to catch a typo"));
		btnMasterPw.setToolTipText(Messages.getString("signin.tooltip.show.hide.master.password",
			"show or hide the typed password"));
		btnGeneratePw.setToolTipText(Messages.getString("signin.tooltip.generate.password",
			"generates a random password and fills both password fields with it - nothing goes to "
				+ "the clipboard, press *** to read it and copy it yourself if you need it "
				+ "elsewhere"));
		cmbKeyFile.setToolTipText(Messages.getString("signin.tooltip.key.file.combo",
			"a previously chosen key file - use Browse to add another, or Create key file... to "
				+ "generate one"));
		btnKeyFileChooser.setToolTipText(
			Messages.getString("signin.tooltip.key.file.chooser", "choose an existing key file"));
		btnCreateKeyFile.setToolTipText(Messages.getString("signin.tooltip.create.key.file",
			"generates a brand-new private key to use as the key file"));
		txtApplicationFile.setToolTipText(Messages
			.getString("signin.tooltip.new.application.file.path", "the new database file's path"));
		btnApplicationFileChooser
			.setToolTipText(Messages.getString("signin.tooltip.new.application.file.chooser",
				"choose where to create the new database file"));
	}

	private static final String HELP_CREATE_TITLE = "Help for creating a new mystic-crypt database";

	private static final String HELP_CREATE_CONTENT = "To create a new mystic-crypt database and encrypt your data,\n"
		+ "first define the application file.\n\n"
		+ "Then set your master key: a password, a private key, or both.\n"
		+ "For a password only, check the password checkbox, leave the private key checkbox\n"
		+ "unchecked and set the password.\n"
		+ "For a private key only, check the private key checkbox, leave the password checkbox\n"
		+ "unchecked and set the private key.\n"
		+ "For both, check both checkboxes and set the password and the private key.\n\n"
		+ "After that you can save the mystic-crypt database by clicking OK.\n"
		+ "Whichever you chose, copy the password, the private key or both to a safe place and\n"
		+ "back them up. The same applies to the mystic-crypt database file.";

	/** The wiki page the Help button opens; it is a page of docs/wiki/ (#868) */
	static final String HELP_LINK = "https://github.com/astrapi69/mystic-crypt-ui/wiki/"
		+ "create-new-mystic-crypt-database";

	protected void onHelp(ActionEvent actionEvent)
	{
		if (isHelpPageReachable(HELP_LINK))
		{
			displayHelpPage(HELP_LINK);
		}
		else
		{
			HelpModelBean helpModelBean = HelpModelBean.builder()
				.title(Messages.getString("signin.help.create.title", HELP_CREATE_TITLE))
				.content(Messages.getString("signin.help.create.content", HELP_CREATE_CONTENT))
				.build();
			IModel<HelpModelBean> helpModel = BaseModel.of(helpModelBean);
			HelpDialog helpDialog = new HelpDialog(MysticCryptApplicationFrame.getInstance(),
				Messages.getString("signin.help.create.dialog.title", HELP_CREATE_TITLE), true,
				helpModel);
			helpDialog.setSize(800, 300);
			ScreenPlacement.centerOverOwner(helpDialog);
			helpDialog.setVisible(true);
		}
	}

	/**
	 * Whether the wiki page can be reached, so the browser is not sent to a page that is not there
	 *
	 * @param helpLink
	 *            the address of the wiki page
	 * @return true when the page answers
	 */
	protected boolean isHelpPageReachable(final String helpLink)
	{
		URL helpUrl = RuntimeExceptionDecorator.decorate(() -> new URI(helpLink).toURL());
		return URLExtensions.isReachable(helpUrl);
	}

	/**
	 * Opens the wiki page in the standard browser
	 *
	 * @param helpLink
	 *            the address of the wiki page
	 */
	protected void displayHelpPage(final String helpLink)
	{
		BrowserControlExtensions.displayURLonStandardBrowser(this, helpLink);
	}

	protected void onCreateKeyFile(final ActionEvent actionEvent)
	{
		privateKeyModelBean = NewPrivateKeyModelBean.builder().build();
		NewPrivateKeyFileDialog dialog = new NewPrivateKeyFileDialog(
			MysticCryptApplicationFrame.getInstance(), NewPrivateKeyFileDialog.dialogTitle(), true,
			BaseModel.of(privateKeyModelBean))
		{
			@Override
			protected void onSave()
			{
				File keyFile = privateKeyModelBean.getPrivateKeyFile();
				cmbKeyFileModel.addElement(keyFile.getAbsolutePath());
				cmbKeyFileModel.setSelectedItem(keyFile.getAbsolutePath());
				MasterPwFileModelBean masterKey = NewMasterPwFilePanel.this.getModelObject();
				masterKey.chooseKeyFile(keyFile);
				masterKey.setPrivateKeyInfo(privateKeyModelBean.getPrivateKeyInfo());
				super.onSave();
			}
		};
		dialog.sizeToContent(950, 560);
		dialog.setVisible(true);
	}

	protected void onGeneratePassword(final ActionEvent actionEvent)
	{
		passwordModel = BaseModel.of(GeneratePasswordModelBean.builder().passwordLength(20)
			.lowercase(true).uppercase(true).digits(true).special(true).build());
		GeneratePasswordDialog dialog = new GeneratePasswordDialog(
			MysticCryptApplicationFrame.getInstance(), GeneratePasswordDialog.dialogTitle(), true,
			passwordModel)
		{
			@Override
			protected void onOk()
			{
				char[] password = passwordModel.getObject().getPassword();
				NewMasterPwFilePanel.this.getModelObject().setMasterPw(password);
				txtMasterPw.setText(String.valueOf(password));
				txtRepeatPw.setText(String.valueOf(password));
				// deliberately nothing else: a generated master password is SHOWN, not copied.
				// It used to go to the system clipboard from here - the credential that opens the
				// whole database, in a surface every other program of the same user can read,
				// before its owner had seen it and without anyone asking. Whoever wants it
				// elsewhere copies it themselves, and that copy is then cleared by the same
				// watchdog as any other, because getting it there was their decision (#367)
				super.onOk();
			}
		};
		dialog.sizeToContent(600, 420);
		dialog.setVisible(true);
	}


	/**
	 * The notice for a key file this database does not take, made on first use: the handlers that
	 * ask for it can run while the base class builds the panel, before field initializers have run
	 *
	 * @return the notice
	 */
	private KeyFileFormatNotice keyFileFormatNotice()
	{
		if (keyFileFormatNotice == null)
		{
			keyFileFormatNotice = new KeyFileFormatNotice(this);
		}
		return keyFileFormatNotice;
	}

	protected void onChangeCmbKeyFile(final ActionEvent actionEvent)
	{
		Object item = cmbKeyFile.getSelectedItem();
		String selectedKeyFilePath = (String)item;
		getModelObject().setSelectedKeyFilePath(selectedKeyFilePath);
		if (StringUtils.isEmpty(selectedKeyFilePath))
		{
			getModelObject().chooseKeyFile(null);
			btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
		}
		else
		{
			File selectedKeyFile = new File(selectedKeyFilePath);
			if (selectedKeyFile.exists())
			{
				getModelObject().chooseKeyFile(selectedKeyFile);
				btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
				keyFileFormatNotice().tellWhenNotTaken(getModelObject());
			}
			if (!selectedKeyFile.exists())
			{
				getModelObject().chooseKeyFile(null);
				cmbKeyFileModel.removeElement(selectedKeyFilePath);
				btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
			}
		}
	}


	protected void onInitializeGroupLayout()
	{
		javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
		this.setLayout(layout);
		layout
			.setHorizontalGroup(
				layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
					.addGroup(layout.createSequentialGroup().addContainerGap().addGroup(layout
						.createParallelGroup(
							javax.swing.GroupLayout.Alignment.LEADING)
						.addGroup(
							layout.createSequentialGroup()
								.addGroup(
									layout
										.createParallelGroup(
											javax.swing.GroupLayout.Alignment.LEADING)
										.addComponent(lblImageHeader,
											javax.swing.GroupLayout.DEFAULT_SIZE,
											javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
										.addGroup(layout.createSequentialGroup().addGroup(layout
											.createParallelGroup(
												javax.swing.GroupLayout.Alignment.LEADING)
											.addGroup(layout.createSequentialGroup()
												.addGap(8, 516, Short.MAX_VALUE)
												.addComponent(btnCreateKeyFile,
													javax.swing.GroupLayout.PREFERRED_SIZE,
													ColumnWidth.atLeast(163, btnCreateKeyFile),
													javax.swing.GroupLayout.PREFERRED_SIZE)
												.addGap(18, 18, 18).addComponent(btnKeyFileChooser,
													javax.swing.GroupLayout.PREFERRED_SIZE,
													ColumnWidth.atLeast(111, btnKeyFileChooser),
													javax.swing.GroupLayout.PREFERRED_SIZE))
											.addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
												layout
													.createSequentialGroup().addGap(0, 212,
														Short.MAX_VALUE)
													.addComponent(cmbKeyFile,
														javax.swing.GroupLayout.PREFERRED_SIZE, 596,
														javax.swing.GroupLayout.PREFERRED_SIZE))
											.addGroup(javax.swing.GroupLayout.Alignment.TRAILING,
												layout.createSequentialGroup().addGroup(layout
													.createParallelGroup(
														javax.swing.GroupLayout.Alignment.LEADING)
													.addGroup(layout.createSequentialGroup()
														.addGap(12, 12, 12)
														.addGroup(layout.createParallelGroup(
															javax.swing.GroupLayout.Alignment.LEADING)
															.addComponent(cbxMasterPw,
																javax.swing.GroupLayout.PREFERRED_SIZE,
																169,
																javax.swing.GroupLayout.PREFERRED_SIZE)
															.addComponent(lblApplicationFile,
																javax.swing.GroupLayout.PREFERRED_SIZE,
																169,
																javax.swing.GroupLayout.PREFERRED_SIZE)
															.addComponent(cbxKeyFile,
																javax.swing.GroupLayout.PREFERRED_SIZE,
																161,
																javax.swing.GroupLayout.PREFERRED_SIZE)))
													.addComponent(lblRepeatPw,
														javax.swing.GroupLayout.Alignment.TRAILING,
														javax.swing.GroupLayout.PREFERRED_SIZE,
														ColumnWidth.atLeast(134,
															lblRepeatPw),
														javax.swing.GroupLayout.PREFERRED_SIZE))
													.addPreferredGap(
														javax.swing.LayoutStyle.ComponentPlacement.RELATED,
														31, Short.MAX_VALUE)
													.addGroup(layout.createParallelGroup(
														javax.swing.GroupLayout.Alignment.LEADING)
														.addComponent(txtApplicationFile,
															javax.swing.GroupLayout.Alignment.TRAILING,
															javax.swing.GroupLayout.PREFERRED_SIZE,
															483,
															javax.swing.GroupLayout.PREFERRED_SIZE)
														.addComponent(txtMasterPw,
															javax.swing.GroupLayout.Alignment.TRAILING,
															javax.swing.GroupLayout.PREFERRED_SIZE,
															483,
															javax.swing.GroupLayout.PREFERRED_SIZE)
														.addComponent(
															txtRepeatPw,
															javax.swing.GroupLayout.Alignment.TRAILING,
															javax.swing.GroupLayout.PREFERRED_SIZE,
															483,
															javax.swing.GroupLayout.PREFERRED_SIZE))
													.addPreferredGap(
														javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
													.addGroup(layout.createParallelGroup(
														javax.swing.GroupLayout.Alignment.TRAILING,
														false)
														.addComponent(btnGeneratePw,
															javax.swing.GroupLayout.DEFAULT_SIZE,
															101, Short.MAX_VALUE)
														.addComponent(btnMasterPw,
															javax.swing.GroupLayout.DEFAULT_SIZE,
															javax.swing.GroupLayout.DEFAULT_SIZE,
															Short.MAX_VALUE)
														.addComponent(btnApplicationFileChooser,
															javax.swing.GroupLayout.DEFAULT_SIZE,
															javax.swing.GroupLayout.DEFAULT_SIZE,
															Short.MAX_VALUE))))
											.addGap(12, 12, 12)))
								.addContainerGap())
						.addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout
							.createSequentialGroup()
							.addComponent(btnHelp, javax.swing.GroupLayout.PREFERRED_SIZE, 122,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED,
								javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
							.addComponent(btnOk, javax.swing.GroupLayout.PREFERRED_SIZE, 140,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
							.addComponent(btnCancel, javax.swing.GroupLayout.PREFERRED_SIZE, 141,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addGap(22, 22, 22)))));
		layout
			.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
				.addGroup(layout.createSequentialGroup().addContainerGap()
					.addComponent(lblImageHeader, javax.swing.GroupLayout.PREFERRED_SIZE, 80,
						javax.swing.GroupLayout.PREFERRED_SIZE)
					.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(txtApplicationFile, javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(btnApplicationFileChooser).addComponent(lblApplicationFile,
							javax.swing.GroupLayout.PREFERRED_SIZE, 35,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addGap(10, 10, 10)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(btnMasterPw)
						.addComponent(txtMasterPw, javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(cbxMasterPw))
					.addGap(18, 18, 18)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(lblRepeatPw)
						.addComponent(txtRepeatPw, javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(btnGeneratePw))
					.addGap(52, 52, 52)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(cmbKeyFile, javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(cbxKeyFile))
					.addGap(18, 18, 18)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(btnKeyFileChooser).addComponent(btnCreateKeyFile))
					.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 81,
						Short.MAX_VALUE)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(btnOk).addComponent(btnCancel).addComponent(btnHelp))
					.addGap(42, 42, 42)));
	}

	private void setEchoChar()
	{
		if (getModelObject().isShowMasterPw())
		{
			getTxtMasterPw().setEchoChar('*');
			getTxtRepeatPw().setEchoChar('*');
		}
		else
		{
			char zero = 0;
			getTxtMasterPw().setEchoChar(zero);
			getTxtRepeatPw().setEchoChar(zero);
		}
	}

	protected void onShowMasterPw(final ActionEvent actionEvent)
	{
		setEchoChar();
		getModelObject().setShowMasterPw(!getModelObject().isShowMasterPw());
	}

	/**
	 * Writes the new database, and only when it was written goes on to {@link #onOk(ActionEvent)}.
	 * A write that fails is reported with the file and the reason, and the dialog stays open so the
	 * input can be corrected (#944)
	 *
	 * @param actionEvent
	 *            the OK button's event
	 */
	private void onOkPressed(final ActionEvent actionEvent)
	{
		if (GuardedCreate.createOrTell(getModelObject(), new FailedWriteDialog(this)))
		{
			onOk(actionEvent);
		}
	}

	/**
	 * Called once the new database is written
	 *
	 * @param actionEvent
	 *            the OK button's event
	 */
	protected void onOk(ActionEvent actionEvent)
	{
		// the repeat has done its work once the database is written with the password it confirmed
		getModelObject().setRepeatPw(null);
	}

	/**
	 * Marks the repeat field when it differs from the master password, and says so in its tooltip
	 * (#879). A repeat still being typed is not called wrong: the mark comes once it is as long as
	 * the password, or when the field is left, and goes as soon as the two are the same
	 *
	 * @param leavingTheField
	 *            whether the focus is leaving the repeat field
	 */
	private void showWhetherTheRepeatMatches(final boolean leavingTheField)
	{
		char[] password = getModelObject().getMasterPw();
		char[] repeat = getModelObject().getRepeatPw();
		boolean typed = repeat != null && repeat.length > 0;
		boolean differs = typed && !SecretComparison.sameCharacters(password, repeat);
		boolean asLongAsThePassword = typed && password != null && repeat.length >= password.length;
		boolean alreadyMarked = OUTLINE_ERROR.equals(txtRepeatPw.getClientProperty(OUTLINE));
		boolean mark = differs && (leavingTheField || asLongAsThePassword || alreadyMarked);
		txtRepeatPw.putClientProperty(OUTLINE, mark ? OUTLINE_ERROR : null);
		txtRepeatPw.setToolTipText(mark
			? Messages.getString("signin.repeat.password.differs",
				"The two passwords differ: type the same password in both fields.")
			: Messages.getString("signin.tooltip.repeat.password",
				"repeat the master password, to catch a typo"));
	}

	protected void onCancel(ActionEvent actionEvent)
	{
	}


	protected void onCheckKeyFile(final ActionEvent actionEvent)
	{
		toggleKeyFileComponents();
		keyFileFormatNotice().tellWhenNotTaken(getModelObject());
	}

	protected void toggleKeyFileComponents()
	{
		boolean cbxKeyFileSelected = cbxKeyFile.isSelected();
		getModelObject().setWithKeyFile(cbxKeyFileSelected);
		btnKeyFileChooser.setEnabled(cbxKeyFileSelected);
		btnCreateKeyFile.setEnabled(cbxKeyFileSelected);
		cmbKeyFile.setEnabled(cbxKeyFileSelected);
		btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
	}

	protected void toggleMasterPwComponents()
	{
		boolean cbxMasterPwSelected = cbxMasterPw.isSelected();
		txtMasterPw.setEnabled(cbxMasterPwSelected);
		txtRepeatPw.setEnabled(cbxMasterPwSelected);
		btnMasterPw.setEnabled(cbxMasterPwSelected);
		btnGeneratePw.setEnabled(cbxMasterPwSelected);
		btnOkStateMachine.onChangeWithMasterPassword(btnOkStateMachine);
	}

	protected void toggleApplicationFileComponents()
	{
		txtMasterPw.setEnabled(cbxMasterPw.isSelected());
		btnMasterPw.setEnabled(cbxMasterPw.isSelected());
		btnKeyFileChooser.setEnabled(cbxKeyFile.isSelected());
	}

	protected void onCheckMasterPw(final ActionEvent actionEvent)
	{
		Object source = actionEvent.getSource();
		if (source instanceof JCheckBox)
		{
			JCheckBox checkBox = (JCheckBox)source;
			getModelObject().setWithMasterPw(checkBox.isSelected());
		}
		toggleMasterPwComponents();
		keyFileFormatNotice().tellWhenNotTaken(getModelObject());
	}


	protected void onApplicationFileChooser(ActionEvent actionEvent)
	{
		JFileChooser fileChooser = DatabaseFileChoice
			.beside(getModelObject().getSelectedApplicationFilePath());
		final int returnVal = fileChooser.showSaveDialog(NewMasterPwFilePanel.this);
		if (returnVal == JFileChooser.APPROVE_OPTION)
		{
			final File selectedApplicationFile = fileChooser.getSelectedFile();
			if (!OverwriteConfirmation.allowsWriting(this, selectedApplicationFile,
				DataClass.IRREPLACEABLE))
			{
				// OK writes the new, empty database to the file chosen here: one that is already
				// there is asked about first, whichever way this dialog was opened (#878)
				return;
			}
			// nothing is created here: OK writes the file, and Cancel leaves the disk as it was;
			// the
			// OK button counts a chosen file before it is there (#944, #952)
			String absolutePath = selectedApplicationFile.getAbsolutePath();
			getModelObject().setApplicationFileInfo(FileInfo.toFileInfo(selectedApplicationFile));
			getModelObject().setSelectedApplicationFilePath(absolutePath);
			txtApplicationFile.setText(absolutePath);
			btnOkStateMachine.onApplicationFileAdded(btnOkStateMachine);
			toggleApplicationFileComponents();
		}
	}

	protected void onKeyFileChooser(ActionEvent actionEvent)
	{
		final int returnVal = keyFileChooser.showSaveDialog(NewMasterPwFilePanel.this);
		if (returnVal == JFileChooser.APPROVE_OPTION)
		{
			final File selectedKeyFile = keyFileChooser.getSelectedFile();
			String absolutePath = selectedKeyFile.getAbsolutePath();
			cmbKeyFileModel.addElement(absolutePath);
			cmbKeyFileModel.setSelectedItem(absolutePath);
			getModelObject().setSelectedKeyFilePath(absolutePath);
			getModelObject().chooseKeyFile(selectedKeyFile);
			btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
			keyFileFormatNotice().tellWhenNotTaken(getModelObject());
		}
	}

}
