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
import java.io.File;
import java.io.Serial;
import java.net.URI;
import java.net.URL;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

import javax.swing.*;
import javax.swing.event.DocumentEvent;

import org.apache.commons.lang3.StringUtils;

import io.github.astrapi69.browser.BrowserControlExtensions;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.app.file.JsonFileStore;
import io.github.astrapi69.mystic.crypt.app.file.xml.ApplicationXmlFileReader;
import io.github.astrapi69.mystic.crypt.app.file.xml.SignInRefusal;
import io.github.astrapi69.mystic.crypt.panel.signin.button.state.ok.BtnOkComponentStateEnum;
import io.github.astrapi69.mystic.crypt.panel.signin.button.state.ok.BtnOkStateMachine;
import io.github.astrapi69.mystic.crypt.panel.signin.button.state.ok.DocumentExtensions;
import io.github.astrapi69.mystic.crypt.plugin.api.DataClass;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteConfirmation;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.settings.MysticCryptSettings;
import io.github.astrapi69.mystic.crypt.ui.form.ColumnWidth;
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.mystic.crypt.ui.work.CancellableWork;
import io.github.astrapi69.mystic.crypt.vault.EntryIdentitySupport;
import io.github.astrapi69.net.url.URLExtensions;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.dialog.help.HelpDialog;
import io.github.astrapi69.swing.filechooser.JFileChooserExtensions;
import io.github.astrapi69.swing.listener.document.DocumentListenerAdapter;
import io.github.astrapi69.swing.model.combobox.GenericMutableComboBoxModel;
import io.github.astrapi69.swing.model.component.JMCheckBox;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.panel.help.HelpModelBean;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.extern.java.Log;

/**
 * The class {@link MasterPwWithApplicationFilePanel} is the sign-in: it asks for a database file
 * and its master key, which is a master password, a key file, or both of them
 */
@Log
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class MasterPwWithApplicationFilePanel extends BasePanel<MasterPwFileModelBean>
{
	@Serial
	private static final long serialVersionUID = 1L;

	/**
	 * Reads the database off the event dispatch thread, so the dialog keeps answering while the key
	 * is derived and Cancel can give it back (#1053)
	 */
	private final transient CancellableWork<ApplicationModelBean> signInRead = CancellableWork
		.ofTheApplication("sign-in-read");

	/**
	 * Whether each input was enabled before the read began, so the end of the read gives back what
	 * the sign-in's own rules had decided and not simply everything
	 */
	private transient Map<JComponent, Boolean> enabledBeforeTheRead = Map.of();

	private javax.swing.JButton btnApplicationFileChooser;
	private javax.swing.JButton btnCancel;
	private javax.swing.JButton btnHelp;
	private javax.swing.JButton btnKeyFileChooser;
	private javax.swing.JButton btnMasterPw;
	private javax.swing.JButton btnNewApplicationFile;
	private javax.swing.JButton btnOk;
	private JMCheckBox cbxKeyFile;
	private JMCheckBox cbxMasterPw;
	private JMComboBox<String, GenericMutableComboBoxModel<String>> cmbApplicationFile;
	private JMComboBox<String, GenericMutableComboBoxModel<String>> cmbKeyFile;
	private javax.swing.JLabel lblApplicationFile;
	private javax.swing.JLabel lblImageHeader;
	/** Says that the database is being opened while the key is derived (#1053) */
	private javax.swing.JLabel lblSignInWorking;
	private JMPasswordField txtMasterPw;
	// ===
	// ===
	// ===
	private JFileChooser keyFileChooser;
	BtnOkStateMachine btnOkStateMachine;

	/** Says why a key file is not taken for a database with a master password (#943) */
	private KeyFileFormatNotice keyFileFormatNotice;
	GenericMutableComboBoxModel<String> cmbKeyFileModel;

	/**
	 * What the remembered sign-in knows about each database, read once from the model this panel
	 * was built with: a "New..." dialog replaces the model of the panel, and the choices of the
	 * other databases must survive that.
	 * <p>
	 * Has no initializer on purpose: the super constructor builds the components, and a field
	 * initializer runs after it and would throw away what was read there (#997)
	 */
	private Map<String, DatabaseSignInChoice> rememberedChoices;
	GenericMutableComboBoxModel<String> cmbApplicationFileModel;

	/**
	 * Instantiates a new {@link MasterPwWithApplicationFilePanel}
	 *
	 * @param model
	 *            the model
	 */
	public MasterPwWithApplicationFilePanel(final IModel<MasterPwFileModelBean> model)
	{
		super(model);
	}


	/**
	 * The component the caret belongs in when this panel is shown.
	 * <p>
	 * Typing the master password is the first thing anyone does here, so that is where the focus
	 * goes. When the master password is not in use - a database opened with a key file alone - the
	 * check box that turns it on takes the focus instead, because the field behind it is not usable
	 * yet and focusing it would leave the keyboard pointing at nothing.
	 *
	 * @return the component to focus, never null
	 */
	public JComponent componentToFocus()
	{
		return txtMasterPw.isEnabled() ? txtMasterPw : cbxMasterPw;
	}

	/** Labels the components in the language of the run */
	private void showTexts()
	{
		lblImageHeader.setText(Messages.getString("signin.header", "Enter Master Key"));
		cbxMasterPw.setText(Messages.getString("signin.label.master.password", "Master Password:"));
		cbxKeyFile.setText(Messages.getString("signin.label.key.file", "Key File:"));
		btnKeyFileChooser.setText(Messages.getString("signin.button.browse", "Browse..."));
		btnHelp.setText(Messages.getString("signin.button.help", "Help"));
		btnOk.setText(Messages.getString("signin.button.ok", "OK"));
		btnCancel.setText(Messages.getString("signin.button.cancel", "Cancel"));
		lblApplicationFile
			.setText(Messages.getString("signin.label.application.file", "Application File"));
		btnApplicationFileChooser.setText(Messages.getString("signin.button.browse", "Browse..."));
		btnNewApplicationFile.setText(Messages.getString("signin.button.new", "New..."));
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();

		lblImageHeader = new javax.swing.JLabel();
		lblSignInWorking = new javax.swing.JLabel(" ");
		lblSignInWorking.setName("lblSignInWorking");
		cbxMasterPw = new JMCheckBox();
		cbxKeyFile = new JMCheckBox();
		txtMasterPw = new JMPasswordField();
		btnMasterPw = new javax.swing.JButton();
		btnKeyFileChooser = new javax.swing.JButton();
		btnHelp = new javax.swing.JButton();
		btnOk = new javax.swing.JButton();
		btnCancel = new javax.swing.JButton();
		lblApplicationFile = new javax.swing.JLabel();
		btnApplicationFileChooser = new javax.swing.JButton();
		btnNewApplicationFile = new javax.swing.JButton();

		setPreferredSize(new java.awt.Dimension(920, 380));

		showTexts();

		txtMasterPw.setText("");

		btnMasterPw.setText("***");

		// stable component names for UI tests (AssertJ-Swing lookups by name)
		cbxMasterPw.setName("cbxMasterPw");
		cbxKeyFile.setName("cbxKeyFile");
		txtMasterPw.setName("txtMasterPw");
		btnMasterPw.setName("btnMasterPw");
		btnKeyFileChooser.setName("btnKeyFileChooser");
		btnHelp.setName("btnHelp");
		btnOk.setName("btnOk");
		btnCancel.setName("btnCancel");
		btnApplicationFileChooser.setName("btnApplicationFileChooser");
		btnNewApplicationFile.setName("btnNewApplicationFile");
		// ===
		// ===
		// ===
		// allow pwfield to copy or cut

		cbxMasterPw.setPropertyModel(
			LambdaModel.of(getModelObject()::isWithMasterPw, getModelObject()::setWithMasterPw));

		cbxKeyFile.setPropertyModel(
			LambdaModel.of(getModelObject()::isWithKeyFile, getModelObject()::setWithKeyFile));

		txtMasterPw.putClientProperty("JPasswordField.cutCopyAllowed", true);

		cbxMasterPw.addActionListener(this::onCheckMasterPw);
		cbxKeyFile.addActionListener(this::onCheckKeyFile);
		btnMasterPw.addActionListener(this::onShowMasterPw);
		btnKeyFileChooser.addActionListener(this::onKeyFileChooser);
		btnOk.addActionListener(this::onOk);
		btnCancel.addActionListener(this::onCancelPressed);
		// pressing Enter in the master-password field confirms the dialog with OK (when OK is
		// enabled), so the user does not have to reach for the button
		txtMasterPw.addActionListener(actionEvent -> {
			if (btnOk.isEnabled())
			{
				btnOk.doClick();
			}
		});

		MasterPwFileModelBean modelObject = getModelObject();
		btnOkStateMachine = BtnOkStateMachine.builder().component(btnOk).modelObject(modelObject)
			.currentState(BtnOkComponentStateEnum.DISABLED).build();
		txtMasterPw.setEnabled(false);
		txtMasterPw.getDocument().addDocumentListener(new DocumentListenerAdapter()
		{
			@Override
			public void onDocumentChanged(DocumentEvent e)
			{
				char[] password = txtMasterPw.getPassword();
				getModelObject().setMasterPw(password);
				DocumentExtensions.processDocumentLength(e, btnOkStateMachine);
			}
		});

		btnApplicationFileChooser.addActionListener(this::onApplicationFileChooser);

		rememberedChoices = modelObject.getChoicesByDatabase() != null
			? new HashMap<>(modelObject.getChoicesByDatabase())
			: new HashMap<>();
		File configDir = MysticCryptApplicationFrame.getInstance().getConfigurationDirectory();
		keyFileChooser = TextAsWritten.inTheNamesOf(new JFileChooser(configDir));
		String selectedKeyFilePath = modelObject.getSelectedKeyFilePath();

		AtomicReference<String> keyFileSelection;
		IModel<String> selectedKeyFileItemModel;
		cmbKeyFileModel = new GenericMutableComboBoxModel<>(modelObject.getKeyFilePaths(),
			selectedKeyFilePath);
		keyFileSelection = new AtomicReference<>(selectedKeyFilePath);
		selectedKeyFileItemModel = LambdaModel.of(keyFileSelection::get, keyFileSelection::set);
		cmbKeyFile = new JMComboBox<>(cmbKeyFileModel, selectedKeyFileItemModel);
		cmbKeyFile.setName("cmbKeyFile");

		if (modelObject.getKeyFileInfo() == null)
		{
			RememberedKeyFileSupport.keyFileOf(selectedKeyFilePath)
				.ifPresent(modelObject::setKeyFileInfo);
		}
		cmbKeyFile.addActionListener(this::onChangeCmbKeyFile);
		String selectedApplicationFilePath = modelObject.getSelectedApplicationFilePath();
		if (!modelObject.getApplicationFilePaths().contains(selectedApplicationFilePath))
		{
			modelObject.getApplicationFilePaths().add(selectedApplicationFilePath);
		}

		AtomicReference<String> applicationFileSelection;
		IModel<String> selectedApplicationFileItemModel;
		applicationFileSelection = new AtomicReference<>(selectedApplicationFilePath);
		selectedApplicationFileItemModel = LambdaModel.of(applicationFileSelection::get,
			applicationFileSelection::set);

		cmbApplicationFileModel = new GenericMutableComboBoxModel<>(
			modelObject.getApplicationFilePaths(), selectedApplicationFilePath);

		cmbApplicationFile = new JMComboBox<>(cmbApplicationFileModel,
			selectedApplicationFileItemModel);
		cmbApplicationFile.setName("cmbApplicationFile");

		if (selectedApplicationFilePath != null && modelObject.getApplicationFileInfo() == null)
		{
			File saf = new File(selectedApplicationFilePath);
			if (saf.exists())
			{
				modelObject.setApplicationFileInfo(FileInfo.toFileInfo(saf));
			}
		}
		cmbApplicationFile.addActionListener(this::onChangeCmbApplicationFile);
		btnHelp.addActionListener(this::onHelp);
		btnNewApplicationFile.addActionListener(this::onNewApplicationFile);

		toggleMasterPwComponents();
		toggleKeyFileComponents();
		// the database the dialog opens on is offered what it was opened with, as one chosen later
		// is (#997)
		offerWhatThisDatabaseWasOpenedWith(selectedApplicationFilePath);

		cbxMasterPw.setToolTipText(Messages.getString("signin.tooltip.master.password.checkbox",
			"unlock using a master password"));
		cbxKeyFile.setToolTipText(
			Messages.getString("signin.tooltip.key.file.checkbox", "unlock using a key file"));
		txtMasterPw.setToolTipText(
			Messages.getString("signin.tooltip.master.password", "the master password"));
		btnMasterPw.setToolTipText(Messages.getString("signin.tooltip.show.hide.master.password",
			"show or hide the typed password"));
		btnKeyFileChooser.setToolTipText(
			Messages.getString("signin.tooltip.key.file.chooser", "choose the key file"));
		cmbKeyFile.setToolTipText(Messages.getString("signin.tooltip.key.file.combo.existing",
			"a previously chosen key file - use Browse to add another"));
		cmbApplicationFile
			.setToolTipText(Messages.getString("signin.tooltip.application.file.combo",
				"a previously opened database file - use Browse to open another, or New... to "
					+ "create one"));
		btnApplicationFileChooser.setToolTipText(Messages.getString(
			"signin.tooltip.application.file.chooser", "choose an existing database file"));
		btnNewApplicationFile.setToolTipText(Messages
			.getString("signin.tooltip.new.application.file", "create a new, empty database file"));
	}

	protected void onApplicationFileChooser(ActionEvent actionEvent)
	{
		JFileChooser fileChooser = DatabaseFileChoice
			.beside((String)cmbApplicationFile.getSelectedItem());
		final int returnVal = fileChooser.showSaveDialog(MasterPwWithApplicationFilePanel.this);
		if (returnVal == JFileChooser.APPROVE_OPTION)
		{
			final File selectedApplicationFile = fileChooser.getSelectedFile();
			String absolutePath = selectedApplicationFile.getAbsolutePath();
			cmbApplicationFileModel.addElement(absolutePath);
			cmbApplicationFileModel.setSelectedItem(absolutePath);
			getModelObject().setApplicationFileInfo(FileInfo.toFileInfo(selectedApplicationFile));
			offerWhatThisDatabaseWasOpenedWith(absolutePath);
			toggleApplicationFileComponents();
			btnOkStateMachine.onApplicationFileAdded(btnOkStateMachine);
		}
	}

	protected void onNewApplicationFile(ActionEvent actionEvent)
	{
		JFileChooser fileChooser = DatabaseFileChoice.ofANewDatabase();
		final int returnVal = fileChooser.showSaveDialog(MasterPwWithApplicationFilePanel.this);
		if (returnVal == JFileChooser.APPROVE_OPTION)
		{
			final File selectedApplicationFile = JFileChooserExtensions
				.getSelectedFileWithFirstExtension(fileChooser);
			if (!OverwriteConfirmation.allowsWriting(this, selectedApplicationFile,
				DataClass.IRREPLACEABLE))
			{
				// OK in "Create your master key" writes an empty database to this file, so one that
				// is already there is asked about first, as the toolbar's New Database does
				// (#300, #878)
				return;
			}
			// nothing is created here: OK in "Create your master key" writes the file, and Cancel
			// leaves the disk as it was (#952)
			String absolutePath = selectedApplicationFile.getAbsolutePath();
			IModel<MasterPwFileModelBean> model = BaseModel.of(MasterPwFileModelBean.builder()
				.applicationFileInfo(FileInfo.toFileInfo(selectedApplicationFile))
				.selectedApplicationFilePath(absolutePath).minPasswordLength(6).withKeyFile(false)
				.withMasterPw(false).showMasterPw(false).build());
			NewMasterPwFileDialog dialog = new NewMasterPwFileDialog(
				MysticCryptApplicationFrame.getInstance(), NewMasterPwFileDialog.dialogTitle(),
				true, model)
			{
				@Override
				protected void onOk(ActionEvent actionEvent)
				{
					super.onOk(actionEvent);
					MasterPwFileModelBean dialogModelObject = this.getModelObject();
					// built without the databases and key files the sign-in remembers, and the
					// sign-in that follows writes this model's lists: they stay
					dialogModelObject.keepTheRememberedPathsOf(
						MasterPwWithApplicationFilePanel.this.getModelObject());
					// the dialog model carries the file the database was actually written to:
					// Browse... in the dialog may have changed it, and the sign-in must open that
					// file, not the one picked first (#890)
					MasterPwWithApplicationFilePanel.this.setModelObject(dialogModelObject);
					MasterPwWithApplicationFilePanel.this.btnOkStateMachine
						.setModelObject(dialogModelObject);
					MasterPwWithApplicationFilePanel.this.cmbKeyFileModel
						.addElement(dialogModelObject.getSelectedKeyFilePath());
					MasterPwWithApplicationFilePanel.this.cmbKeyFileModel
						.setSelectedItem(dialogModelObject.getSelectedKeyFilePath());
				}
			};
			dialog.sizeToContent(840, 520);
			dialog.setVisible(true);
			// after OK the panel model is the dialog model and names the written file; after
			// Cancel it is unchanged and the first chooser file stays the offer
			String writtenPath = getModelObject().getSelectedApplicationFilePath() != null
				? getModelObject().getSelectedApplicationFilePath()
				: absolutePath;
			cmbApplicationFileModel.addElement(writtenPath);
			cmbApplicationFileModel.setSelectedItem(writtenPath);
			toggleApplicationFileComponents();
			btnOkStateMachine.onApplicationFileAdded(btnOkStateMachine);
		}
	}

	private static final String HELP_OPEN_TITLE = "Help for signing in to your database";

	private static final String HELP_OPEN_CONTENT = "Your mystic-crypt database is an encrypted file.\n\n"
		+ "To open it you need your master key.\n"
		+ "Your master key consists of a password, a private key, or both.\n\n"
		+ "The master key is set when the mystic-crypt database is created.\n"
		+ "If you chose only a password when you created it, enter only your password.\n"
		+ "If you chose only a private key, select only the private key.\n"
		+ "If you chose both, enter your password and select your private key.\n"
		+ "After you have set the master key, open your mystic-crypt database by clicking OK.";

	/** The wiki page the Help button opens; it is a page of docs/wiki/ (#868) */
	static final String HELP_LINK = "https://github.com/astrapi69/mystic-crypt-ui/wiki/"
		+ "open-existing-mystic-crypt-database";

	protected void onHelp(ActionEvent actionEvent)
	{
		if (isHelpPageReachable(HELP_LINK))
		{
			displayHelpPage(HELP_LINK);
		}
		else
		{
			HelpModelBean helpModelBean = HelpModelBean.builder()
				.title(Messages.getString("signin.help.open.title", HELP_OPEN_TITLE))
				.content(Messages.getString("signin.help.open.content", HELP_OPEN_CONTENT)).build();
			IModel<HelpModelBean> helpModel = BaseModel.of(helpModelBean);
			HelpDialog helpDialog = new HelpDialog(MysticCryptApplicationFrame.getInstance(),
				Messages.getString("signin.help.open.dialog.title", HELP_OPEN_TITLE), true,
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

	protected void onChangeCmbApplicationFile(final ActionEvent actionEvent)
	{
		Object item = cmbApplicationFile.getSelectedItem();
		String selectedApplicationFilePath = (String)item;
		getModelObject().setSelectedApplicationFilePath(selectedApplicationFilePath);
		if (StringUtils.isEmpty(selectedApplicationFilePath))
		{
			getModelObject().setApplicationFileInfo(null);
			btnOkStateMachine.onApplicationFileAdded(btnOkStateMachine);
		}
		else
		{
			File selectedApplicationFile = new File(selectedApplicationFilePath);
			if (selectedApplicationFile.exists())
			{
				getModelObject()
					.setApplicationFileInfo(FileInfo.toFileInfo(selectedApplicationFile));
				if (!getModelObject().getApplicationFilePaths()
					.contains(selectedApplicationFile.getAbsolutePath()))
				{
					getModelObject().getApplicationFilePaths()
						.add(selectedApplicationFile.getAbsolutePath());
				}
				offerWhatThisDatabaseWasOpenedWith(selectedApplicationFilePath);
				btnOkStateMachine.onApplicationFileAdded(btnOkStateMachine);
			}
			else if (!selectedApplicationFile.exists())
			{
				getModelObject().setApplicationFileInfo(null);
				cmbApplicationFileModel.removeElement(selectedApplicationFilePath);
				btnOkStateMachine.onApplicationFileAdded(btnOkStateMachine);
			}
		}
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

	/**
	 * Sets the key file field and both checkboxes from what the last sign-in to the chosen database
	 * used, and leaves them as they are for a database the remembered sign-in has no entry for
	 * (#997)
	 *
	 * @param databasePath
	 *            the database that was chosen
	 */
	private void offerWhatThisDatabaseWasOpenedWith(final String databasePath)
	{
		RememberedKeyFileSupport.choiceFor(rememberedChoices, databasePath).ifPresent(choice -> {
			// the factors first: choosing the key file below runs onChangeCmbKeyFile, whose format
			// notice speaks only when the key file is a factor of this sign-in
			cbxMasterPw.setSelected(choice.isWithMasterPw());
			getModelObject().setWithMasterPw(choice.isWithMasterPw());
			toggleMasterPwComponents();
			cbxKeyFile.setSelected(choice.isWithKeyFile());
			toggleKeyFileComponents();
			String keyFilePath = choice.getKeyFilePath();
			if (!isListedKeyFile(keyFilePath))
			{
				cmbKeyFileModel.addElement(keyFilePath);
			}
			// the combo box listens to its model and runs onChangeCmbKeyFile itself when the
			// selection changes; a selection that does not change needs no run, the model already
			// holds it
			cmbKeyFileModel.setSelectedItem(keyFilePath);
		});
	}

	private boolean isListedKeyFile(final String keyFilePath)
	{
		for (int index = 0; index < cmbKeyFileModel.getSize(); index++)
		{
			if (java.util.Objects.equals(keyFilePath, cmbKeyFileModel.getElementAt(index)))
			{
				return true;
			}
		}
		return false;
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
				if (!getModelObject().getKeyFilePaths().contains(selectedKeyFile.getAbsolutePath()))
				{
					getModelObject().getKeyFilePaths().add(selectedKeyFile.getAbsolutePath());
				}
				btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
				keyFileFormatNotice().tellWhenNotTaken(getModelObject());
			}
			else if (!selectedKeyFile.exists())
			{
				getModelObject().chooseKeyFile(null);
				cmbKeyFileModel.removeElement(selectedKeyFilePath);
				btnOkStateMachine.onSetKeyFile(btnOkStateMachine);
			}
		}
	}

	protected void onInitializeGroupLayout()
	{
		int buttonWidth = ColumnWidth.atLeast(102, btnApplicationFileChooser, btnNewApplicationFile,
			btnMasterPw, btnKeyFileChooser);
		// what the two button columns need beyond their usual width comes out of the dropdown, so
		// the dialog keeps its size
		int dropdownWidth = 435 - 2 * (buttonWidth - 102);
		javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
		this.setLayout(layout);
		layout.setHorizontalGroup(layout
			.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
			.addGroup(layout.createSequentialGroup().addContainerGap().addGroup(layout
				.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
				.addGroup(layout.createSequentialGroup()
					.addComponent(lblImageHeader, javax.swing.GroupLayout.DEFAULT_SIZE,
						javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
					.addGap(24, 24, 24))
				.addGroup(javax.swing.GroupLayout.Alignment.LEADING,
					layout.createSequentialGroup().addGroup(layout
						.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
						.addComponent(lblSignInWorking, javax.swing.GroupLayout.Alignment.LEADING,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
						.addGroup(layout.createSequentialGroup()
							.addComponent(btnHelp, javax.swing.GroupLayout.PREFERRED_SIZE, 122,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED,
								javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
							.addComponent(btnOk, javax.swing.GroupLayout.PREFERRED_SIZE, 140,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addGap(18, 18, 18).addComponent(btnCancel,
								javax.swing.GroupLayout.PREFERRED_SIZE, 141,
								javax.swing.GroupLayout.PREFERRED_SIZE))
						.addGroup(layout.createSequentialGroup().addGroup(layout
							.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
							.addComponent(cbxMasterPw, javax.swing.GroupLayout.Alignment.LEADING,
								javax.swing.GroupLayout.DEFAULT_SIZE, 180, Short.MAX_VALUE)
							.addComponent(lblApplicationFile,
								javax.swing.GroupLayout.Alignment.LEADING,
								javax.swing.GroupLayout.DEFAULT_SIZE,
								javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
							.addComponent(cbxKeyFile, javax.swing.GroupLayout.DEFAULT_SIZE,
								javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
							.addGap(18, 18, 18)
							.addGroup(layout
								.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
								.addComponent(txtMasterPw)
								.addGroup(layout.createSequentialGroup()
									.addComponent(cmbApplicationFile, 0, dropdownWidth,
										Short.MAX_VALUE)
									.addGap(18, 18, 18).addComponent(btnApplicationFileChooser,
										javax.swing.GroupLayout.PREFERRED_SIZE, buttonWidth,
										javax.swing.GroupLayout.PREFERRED_SIZE))
								.addComponent(cmbKeyFile, 0, javax.swing.GroupLayout.DEFAULT_SIZE,
									Short.MAX_VALUE))
							.addGap(18, 18, 18)
							.addGroup(layout
								.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
								.addComponent(btnMasterPw,
									javax.swing.GroupLayout.Alignment.TRAILING,
									javax.swing.GroupLayout.PREFERRED_SIZE, buttonWidth,
									javax.swing.GroupLayout.PREFERRED_SIZE)
								.addComponent(btnKeyFileChooser,
									javax.swing.GroupLayout.Alignment.TRAILING,
									javax.swing.GroupLayout.PREFERRED_SIZE, buttonWidth,
									javax.swing.GroupLayout.PREFERRED_SIZE)
								.addComponent(btnNewApplicationFile,
									javax.swing.GroupLayout.Alignment.TRAILING,
									javax.swing.GroupLayout.PREFERRED_SIZE, buttonWidth,
									javax.swing.GroupLayout.PREFERRED_SIZE))))
						.addContainerGap(50, Short.MAX_VALUE)))));
		layout.setVerticalGroup(layout
			.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
			.addGroup(layout.createSequentialGroup().addGroup(layout
				.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
				.addGroup(layout.createSequentialGroup().addContainerGap()
					.addComponent(lblImageHeader, javax.swing.GroupLayout.PREFERRED_SIZE, 34,
						javax.swing.GroupLayout.PREFERRED_SIZE)
					.addGap(54, 54, 54))
				.addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
						.addComponent(lblApplicationFile, javax.swing.GroupLayout.PREFERRED_SIZE,
							35, javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(cmbApplicationFile, javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(btnApplicationFileChooser)
						.addComponent(btnNewApplicationFile))
					.addGap(18, 18, 18)))
				.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
					// CENTER, not BASELINE: a BASELINE group whose sibling combo-box models are
					// mutated at runtime triggers a known GroupLayout NPE
					// (ComponentSpring.getBaseline: "horizontalSpring is null")
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
						.addComponent(txtMasterPw, javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE)
						.addComponent(cbxMasterPw, javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
					.addGroup(layout.createSequentialGroup().addComponent(btnMasterPw).addGap(0, 0,
						Short.MAX_VALUE)))
				.addGap(18, 18, 18)
				.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.CENTER)
					.addComponent(cmbKeyFile, javax.swing.GroupLayout.PREFERRED_SIZE,
						javax.swing.GroupLayout.DEFAULT_SIZE,
						javax.swing.GroupLayout.PREFERRED_SIZE)
					.addComponent(btnKeyFileChooser).addComponent(cbxKeyFile,
						javax.swing.GroupLayout.PREFERRED_SIZE, 35,
						javax.swing.GroupLayout.PREFERRED_SIZE))
				.addGap(18, 18, 18).addComponent(lblSignInWorking)
				.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 112,
					Short.MAX_VALUE)
				.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
					.addComponent(btnHelp).addComponent(btnOk).addComponent(btnCancel))
				.addGap(42, 42, 42)));
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeGroupLayout();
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
		cmbKeyFile.setEnabled(cbxKeyFileSelected);
		btnKeyFileChooser.setEnabled(cbxKeyFileSelected);
		btnOkStateMachine.onChangeWithKeyFile(btnOkStateMachine);
	}

	protected void toggleMasterPwComponents()
	{
		boolean cbxMasterPwSelected = cbxMasterPw.isSelected();
		txtMasterPw.setEnabled(cbxMasterPwSelected);
		btnMasterPw.setEnabled(cbxMasterPwSelected);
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
		if (source instanceof JMCheckBox)
		{
			JMCheckBox checkBox = (JMCheckBox)source;
			getModelObject().setWithMasterPw(checkBox.isSelected());
		}
		toggleMasterPwComponents();
		keyFileFormatNotice().tellWhenNotTaken(getModelObject());
		if (txtMasterPw.isEnabled())
		{
			// turning the master password on means the password is typed next, so the caret goes
			// there rather than leaving the user to reach for the field
			txtMasterPw.requestFocusInWindow();
		}
	}

	protected void onKeyFileChooser(ActionEvent actionEvent)
	{
		final int returnVal = keyFileChooser.showSaveDialog(MasterPwWithApplicationFilePanel.this);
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

	/**
	 * Signs in with what the panel holds. The database is read off the event dispatch thread
	 * (#1053): the dialog says that it opens the database, takes no other input meanwhile, and its
	 * Cancel gives up the read and leaves the dialog open with nothing read. A failed attempt is
	 * shown to the user as a dialog here and leaves the dialog open, so the input can be corrected
	 * (#251); a successful one ends in {@link #onSignedIn()}, which is where the enclosing dialog
	 * closes.
	 * <p>
	 * A read that succeeds removes the backup a save kept, because the read proves the file good
	 * (#847); that holds for a read that is cancelled after it succeeded as well, since the file
	 * was read all the same.
	 *
	 * @param actionEvent
	 *            the event of the OK button
	 */
	protected void onOk(ActionEvent actionEvent)
	{
		MasterPwFileModelBean credentials = getModelObject();
		showTheRead();
		signInRead.start(() -> ApplicationXmlFileReader.read(credentials),
			new CancellableWork.Answer<>()
			{
				@Override
				public void done(final ApplicationModelBean applicationModelBean)
				{
					endTheRead();
					signInWith(credentials, applicationModelBean);
				}

				@Override
				public void failed(final Exception failure)
				{
					endTheRead();
					showRefusal(failure);
				}

				@Override
				public void cancelled()
				{
					endTheRead();
				}
			});
	}

	/**
	 * Takes over what the read brought, remembers the sign-in, and ends in {@link #onSignedIn()}.
	 * What fails on the way is shown like a refused sign-in, and the dialog stays open
	 */
	private void signInWith(final MasterPwFileModelBean credentials,
		final ApplicationModelBean applicationModelBean)
	{
		if (applicationModelBean == null)
		{
			return;
		}
		try
		{
			takeOver(credentials, applicationModelBean);
		}
		catch (Exception exception)
		{
			showRefusal(exception);
			return;
		}
		onSignedIn();
	}

	private void takeOver(final MasterPwFileModelBean credentials,
		final ApplicationModelBean applicationModelBean) throws Exception
	{
		MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame.getInstance();
		if (applicationModelBean.isDirty())
		{
			applicationModelBean.setDirty(false);
		}
		// entries written before identifiers were maintained have none, and only assigning
		// them on load reaches the oldest data - the data most worth referencing. What
		// loading may and may not do to them is written on migrateOnLoad; notably it does
		// not mark the model as changed, so opening a vault never asks about saving one
		// (#272, decided in the issue)
		EntryIdentitySupport.migrateOnLoad(applicationModelBean);
		applicationModelBean.setSignedIn(true);
		applicationFrame.setModelObject(applicationModelBean);
		MasterPwFileModelBean masterPwFileModelBean = applicationModelBean
			.getMasterPwFileModelBean();
		MemoizedSigninModelBean memoizedSigninModelBean = masterPwFileModelBean
			.toMemoizedSigninModelBean(credentials);
		memoizedSigninModelBean.setChoicesByDatabase(rememberSignInOf(credentials));
		if (!MysticCryptSettings
			.rememberKeyFilesForWriting(applicationFrame.getConfigurationDirectory()))
		{
			memoizedSigninModelBean = memoizedSigninModelBean.withoutKeyFilePaths();
		}
		File memoizedSigninFile = new File(applicationFrame.getConfigurationDirectory(),
			MysticCryptApplicationFrame.MEMOIZED_SIGNIN_JSON_FILENAME);
		// a remembered sign-in that could not be read is kept aside first (#1082)
		JsonFileStore.write(memoizedSigninModelBean, memoizedSigninFile,
			MemoizedSigninModelBean.class);
	}

	/**
	 * Shows why the sign-in was refused, in the bundle's words, and logs the failure by its types
	 * ({@link SignInRefusal})
	 */
	private void showRefusal(final Exception exception)
	{
		SignInRefusal refusal = SignInRefusal.of(exception);
		JOptionPane.showMessageDialog(this, refusal.getHtml(), refusal.getTitle(),
			JOptionPane.ERROR_MESSAGE);
		log.log(Level.SEVERE, refusal.getTitle(), refusal.getToldByItsTypes());
	}

	/**
	 * Says that the database is being opened and takes the input away until the read has answered,
	 * so the credentials the read works with cannot change under it and OK cannot read twice.
	 * Cancel and Help stay
	 */
	private void showTheRead()
	{
		Map<JComponent, Boolean> enabled = new LinkedHashMap<>();
		for (JComponent input : inputsOfTheSignIn())
		{
			enabled.put(input, input.isEnabled());
			input.setEnabled(false);
		}
		enabledBeforeTheRead = enabled;
		lblSignInWorking.setText(Messages.getString("signin.reading",
			"Opening the database: the key is being derived from the password ..."));
	}

	/** Gives the input back as it was before the read began */
	private void endTheRead()
	{
		enabledBeforeTheRead.forEach((input, enabled) -> input.setEnabled(enabled));
		enabledBeforeTheRead = Map.of();
		lblSignInWorking.setText(" ");
	}

	private List<JComponent> inputsOfTheSignIn()
	{
		return List.of(cmbApplicationFile, btnApplicationFileChooser, btnNewApplicationFile,
			cbxMasterPw, txtMasterPw, btnMasterPw, cbxKeyFile, cmbKeyFile, btnKeyFileChooser,
			btnOk);
	}

	/**
	 * Called once a sign-in has succeeded and the application holds what was read; the enclosing
	 * dialog closes here. Does nothing by default
	 */
	protected void onSignedIn()
	{
	}

	/**
	 * Cancel gives up the read while one runs and leaves the dialog open with nothing read (#1053);
	 * otherwise it ends the sign-in as before
	 */
	private void onCancelPressed(final ActionEvent actionEvent)
	{
		if (signInRead.isRunning())
		{
			signInRead.cancel();
			return;
		}
		onCancel(actionEvent);
	}

	/**
	 * The remembered choices with the sign-in that just succeeded added, so the next start offers
	 * this database with the key file and the factors it was opened with (#997)
	 */
	private Map<String, DatabaseSignInChoice> rememberSignInOf(
		final MasterPwFileModelBean signedInWith)
	{
		String keyFilePath = signedInWith.isWithKeyFile()
			&& signedInWith.getSelectedKeyFilePath() != null
				? signedInWith.getSelectedKeyFilePath()
				: "";
		DatabaseSignInChoice choice = DatabaseSignInChoice.builder().keyFilePath(keyFilePath)
			.withKeyFile(signedInWith.isWithKeyFile()).withMasterPw(signedInWith.isWithMasterPw())
			.build();
		// the file that was opened, which Browse... and the dropdown both set, whatever path the
		// model remembers as selected
		String openedPath = signedInWith.getApplicationFileInfo() != null
			? signedInWith.getApplicationFileInfo().toFile().getAbsolutePath()
			: signedInWith.getSelectedApplicationFilePath();
		rememberedChoices = RememberedKeyFileSupport.remember(rememberedChoices, openedPath,
			choice);
		return rememberedChoices;
	}

	protected void onCancel(ActionEvent actionEvent)
	{
		MysticCryptApplicationFrame applicationFrame = MysticCryptApplicationFrame.getInstance();
		ApplicationModelBean applicationModelBean = ApplicationModelBean.builder().build();
		if (applicationModelBean != null)
		{
			applicationModelBean.setSignedIn(false);
		}
		applicationFrame.setModelObject(applicationModelBean);
	}

	protected void onShowMasterPw(final ActionEvent actionEvent)
	{
		setEchoChar();
		getModelObject().setShowMasterPw(!getModelObject().isShowMasterPw());
	}

	private void setEchoChar()
	{
		if (getModelObject().isShowMasterPw())
		{
			getTxtMasterPw().setEchoChar('*');
		}
		else
		{
			char zero = 0;
			getTxtMasterPw().setEchoChar(zero);
		}
	}
}
