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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation.character;

import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.logging.Level;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.TableColumn;

import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule;
import io.github.astrapi69.file.read.ReadFileExtensions;
import io.github.astrapi69.file.write.StoreFileExtensions;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationKeyAvailability;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationMessages;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationRuleTableXml;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationVaultKey;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleTableHoldsAForeignTypeException;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleTableRow;
import io.github.astrapi69.mystic.crypt.ui.form.TextAsWritten;
import io.github.astrapi69.mystic.crypt.ui.form.ToolForm;
import io.github.astrapi69.mystic.crypt.ui.screen.OwnedDialogs;
import io.github.astrapi69.mystic.crypt.write.DataClass;
import io.github.astrapi69.mystic.crypt.write.OverwriteConfirmation;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.table.GenericJTable;
import io.github.astrapi69.swing.table.editor.DeleteRowButtonEditor;
import io.github.astrapi69.swing.table.editor.TableCellButtonEditor;
import io.github.astrapi69.swing.table.renderer.TableCellButtonRendererFactory;
import io.github.astrapi69.throwable.RuntimeExceptionDecorator;
import lombok.Getter;
import lombok.NonNull;
import lombok.extern.java.Log;


@Getter
@Log
public class ObfuscationOperationRuleTablePanel extends BasePanel<ObfuscationOperationModelBean>
{

	private static final long serialVersionUID = 1L;

	/** How many rows of the rule table are visible before the window is made taller */
	private static final int VISIBLE_RULE_ROWS = 10;

	private javax.swing.JButton btnExport;
	private javax.swing.JButton btnImport;
	private JFileChooser fileChooser;
	private FileNameExtensionFilter fileNameExtensionFilter;
	private JLabel lblKeyRules;
	private JScrollPane scpKeyRules;
	private GenericJTable<RuleTableRow<Character, ObfuscationOperationRule<Character, Character>>> tblKeyRules;

	public ObfuscationOperationRuleTablePanel()
	{
		this(BaseModel.of(ObfuscationOperationModelBean.builder().build()));

	}

	public ObfuscationOperationRuleTablePanel(
		@NonNull final IModel<ObfuscationOperationModelBean> model)
	{
		super(model);
	}

	protected void onDeleteObfuscationOperationRule(
		ObfuscationOperationRule<Character, Character> selected)
	{
	}

	protected void onEditObfuscationOperationRule(
		ObfuscationOperationRule<Character, Character> selected)
	{
	}

	/**
	 * Encrypts the rule table with the signed-in database's key pair and writes it to a file the
	 * user chooses. Refuses first, before the file chooser even opens, when the database has no key
	 * - see {@link ObfuscationKeyAvailability} (#357)
	 *
	 * @param actionEvent
	 *            the click that triggered this
	 */
	protected void onExport(final ActionEvent actionEvent)
	{
		ObfuscationVaultKey vaultKey = ObfuscationVaultKey.current();
		if (!ObfuscationKeyAvailability.keyIsAvailable(vaultKey))
		{
			JOptionPane.showMessageDialog(this, ObfuscationKeyAvailability.refusalMessage(),
				ObfuscationKeyAvailability.refusalTitle(), JOptionPane.WARNING_MESSAGE);
			return;
		}
		fileChooser.setFileFilter(fileNameExtensionFilter);
		final int returnVal = fileChooser.showSaveDialog(ObfuscationOperationRuleTablePanel.this);
		// a file that is there is not replaced without asking (#300)
		if (returnVal == JFileChooser.APPROVE_OPTION && OverwriteConfirmation.allowsWriting(this,
			fileChooser.getSelectedFile(), DataClass.DERIVED))
		{
			List<RuleTableRow<Character, ObfuscationOperationRule<Character, Character>>> rows = getModelObject()
				.getTableModel().getData();
			final File selectedFile = fileChooser.getSelectedFile();


			String xml = ObfuscationRuleTableXml.toXml(rows);
			byte[] encrypted = vaultKey.encrypt(xml);

			RuntimeExceptionDecorator
				.decorate(() -> StoreFileExtensions.toFile(selectedFile, encrypted));
		}
	}

	/**
	 * Reads a file the user chooses and decrypts it with the signed-in database's key pair. Refuses
	 * first, before the file chooser even opens, when the database has no key - the same guard as
	 * {@link #onExport(ActionEvent)} (#357)
	 *
	 * @param actionEvent
	 *            the click that triggered this
	 */
	protected void onImport(final ActionEvent actionEvent)
	{
		ObfuscationVaultKey vaultKey = ObfuscationVaultKey.current();
		if (!ObfuscationKeyAvailability.keyIsAvailable(vaultKey))
		{
			JOptionPane.showMessageDialog(this, ObfuscationKeyAvailability.refusalMessage(),
				ObfuscationKeyAvailability.refusalTitle(), JOptionPane.WARNING_MESSAGE);
			return;
		}
		fileChooser.setFileFilter(fileNameExtensionFilter);
		final int returnVal = fileChooser.showOpenDialog(ObfuscationOperationRuleTablePanel.this);
		if (returnVal == JFileChooser.APPROVE_OPTION)
		{
			final File selectedFile = fileChooser.getSelectedFile();
			try
			{
				byte[] encrypted = ReadFileExtensions.readFileToBytearray(selectedFile);

				String xml = vaultKey.decrypt(encrypted);

				List<RuleTableRow<Character, ObfuscationOperationRule<Character, Character>>> rows = ObfuscationRuleTableXml
					.toOperationRules(xml);

				getModelObject().getTableModel().setData(rows);
				getModelObject().getTableModel().fireTableDataChanged();
			}
			catch (final RuleTableHoldsAForeignTypeException refused)
			{
				log.log(Level.SEVERE, refused.getMessage(), refused);
				OwnedDialogs.tell(this, ObfuscationRuleTableXml.refusalMessage(refused),
					ObfuscationRuleTableXml.refusalTitle(), JOptionPane.ERROR_MESSAGE);
			}
			catch (final IOException e)
			{
				log.log(Level.SEVERE, e.getLocalizedMessage(), e);
			}
		}
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();

		String editText = EditableCharacterObfuscationOperationRulesTableModel.EDIT;
		String deleteText = EditableCharacterObfuscationOperationRulesTableModel.DELETE;

		lblKeyRules = new JLabel();
		tblKeyRules = TextAsWritten
			.inTheCellsOf(new GenericJTable<>(getModelObject().getTableModel()));
		// the table opens showing ten rows and takes every further row from the height the window
		// is given, instead of the fixed 217 px the hand written GroupLayout pinned it to
		tblKeyRules.setPreferredScrollableViewportSize(new Dimension(
			tblKeyRules.getPreferredSize().width, tblKeyRules.getRowHeight() * VISIBLE_RULE_ROWS));
		scpKeyRules = ToolForm.scrolled(tblKeyRules);
		btnImport = new javax.swing.JButton();
		btnExport = new javax.swing.JButton();
		btnImport.setName("btnImport");
		btnExport.setName("btnExport");

		lblKeyRules.setText("Table of key rules for obfuscate");

		btnImport.setText("Import");
		btnExport.setText("Export");

		// disabled while the signed-in database has no key to encrypt or decrypt with, rather than
		// enabled and throwing on the ordinary case of a master-password-only database (#357);
		// without a running application, as in a panel test, there is no key either
		boolean keyAvailable = ObfuscationKeyAvailability
			.keyIsAvailable(ObfuscationVaultKey.current());
		btnImport.setEnabled(keyAvailable);
		btnExport.setEnabled(keyAvailable);
		btnImport.setToolTipText(keyAvailable
			? ObfuscationMessages.getString("obfuscation.rule.table.tooltip.import.button",
				"loads rules from a file, decrypted with the signed-in database's key pair - only works while signed in")
			: ObfuscationKeyAvailability.disabledTooltip());
		btnExport.setToolTipText(keyAvailable
			? ObfuscationMessages.getString("obfuscation.rule.table.tooltip.export.button",
				"saves the rules below to a file, encrypted with the signed-in database's key pair - only works while signed in")
			: ObfuscationKeyAvailability.disabledTooltip());

		final TableColumn editValueColumn = tblKeyRules.getColumn(editText);

		editValueColumn
			.setCellRenderer(TableCellButtonRendererFactory.newTableCellButtonRenderer(editText));

		editValueColumn.setCellEditor(new TableCellButtonEditor()
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onGetCellEditorValue()
			{
				@SuppressWarnings("unchecked")
				ObfuscationOperationRule<Character, Character> selected = (ObfuscationOperationRule<Character, Character>)this
					.getValue();
				onEditObfuscationOperationRule(selected);
			}

			@Override
			protected String onSetText()
			{
				return editText;
			}
		});

		final TableColumn deleteValueColumn = tblKeyRules.getColumn(deleteText);

		deleteValueColumn.setCellEditor(new DeleteRowButtonEditor());

		deleteValueColumn
			.setCellRenderer(TableCellButtonRendererFactory.newTableCellButtonRenderer(deleteText));

		btnImport.addActionListener(this::onImport);
		btnExport.addActionListener(this::onExport);

		// without a running application, as in a panel test, the chooser starts in the user home
		MysticCryptApplicationFrame application = MysticCryptApplicationFrame.getInstance();
		fileChooser = TextAsWritten.inTheNamesOf(new JFileChooser(application != null
			? application.getConfigurationDirectory()
			: new File(System.getProperty("user.home"))));

		fileNameExtensionFilter = new FileNameExtensionFilter(
			"Mystic crypt obfuscation files (*.obf)", "obf");
	}

	/**
	 * Lays this panel out with the shared tool window form: the caption over the whole width, the
	 * table of rules taking the height the window has left, and the buttons under it
	 */
	protected void onInitializeToolFormLayout()
	{
		setLayout(ToolForm.newLayout());

		add(lblKeyRules, ToolForm.WIDE);
		add(scpKeyRules, ToolForm.GROWING);
		add(ToolForm.buttons(btnImport, btnExport), ToolForm.BUTTON_ROW);
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeToolFormLayout();
	}

}
