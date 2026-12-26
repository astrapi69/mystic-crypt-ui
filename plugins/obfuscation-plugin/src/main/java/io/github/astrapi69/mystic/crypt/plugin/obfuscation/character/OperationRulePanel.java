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

import java.awt.event.ActionEvent;
import java.util.Optional;

import javax.swing.*;

import com.google.common.collect.BiMap;

import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationOperationRule;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.obfuscation.character.ObfuscatorExtensions;
import io.github.astrapi69.mystic.crypt.panel.keygen.EnDecryptPanel;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.EmptyRuleTable;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ModeContext;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationMessages;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleTableRow;
import io.github.astrapi69.mystic.crypt.ui.form.ToolForm;
import io.github.astrapi69.mystic.crypt.ui.screen.OwnedDialogs;
import io.github.astrapi69.swing.base.BasePanel;
import lombok.Getter;

@Getter
public class OperationRulePanel extends BasePanel<ObfuscationOperationModelBean>
{

	private static final long serialVersionUID = 1L;
	private EnDecryptPanel enDecryptPanel;
	private ObfuscationOperationRulePanel simpleRulePanel;
	private ObfuscationOperationRuleTablePanel simpleRuleTablePanel;

	public OperationRulePanel()
	{
		this(BaseModel.of(ObfuscationOperationModelBean.builder()
			.tableModel(EditableCharacterObfuscationOperationRulesTableModel.builder().build())
			.build()));
	}

	public OperationRulePanel(final IModel<ObfuscationOperationModelBean> model)
	{
		super(model);
	}

	/**
	 * Adds the rule the form describes, or stores it when it is the edited one. What cannot be a
	 * rule is refused in a dialog, and the form keeps what was typed
	 *
	 * @param actionEvent
	 *            the click that triggered this
	 */
	protected void onAdd(final ActionEvent actionEvent)
	{
		final ObfuscationOperationRulePanelModel typed = simpleRulePanel.getRuleModelObject();
		if (typed.getOriginalCharacter().isEmpty())
		{
			warn("Original character is empty", "Please choose a value for the original character");
			return;
		}
		if (typed.getReplaceWith().isEmpty())
		{
			warn("Replace with character is empty",
				"Please choose a value for the replace with character");
			return;
		}
		final RuleIndexes indexes = RuleIndexes.of(typed.getIndexes());
		if (!indexes.unreadable().isEmpty())
		{
			warnOfAnIndexThatIsNone(indexes.unreadable().get(0));
			return;
		}
		final ObfuscationOperationRule<Character, Character> rule = ObfuscationOperationRule
			.<Character, Character> builder().character(typed.getOriginalCharacter().charAt(0))
			.replaceWith(typed.getReplaceWith().charAt(0)).indexes(indexes.positions())
			.operation(typed.getOperation()).build();
		if (isTheEditedRule(rule) ? store(rule) : add(rule))
		{
			emptyTheForm();
		}
	}

	private boolean isTheEditedRule(final ObfuscationOperationRule<Character, Character> rule)
	{
		return getModelObject().getSelected() != null
			&& getModelObject().getSelected().getCharacter().equals(rule.getCharacter())
			&& ModeContext.UPDATE.equals(getModelObject().getProccessMode());
	}

	/** Writes the values into the row of the edited rule; false when they were refused */
	private boolean store(final ObfuscationOperationRule<Character, Character> rule)
	{
		final Optional<RuleTableRow<Character, ObfuscationOperationRule<Character, Character>>> row = getModelObject()
			.getTableModel().indexOf(rule.getCharacter());
		if (row.isPresent())
		{
			final ObfuscationOperationRule<Character, Character> edited = row.get().getValue();
			if (!edited.getReplaceWith().equals(rule.getReplaceWith())
				&& isReplacement(rule.getReplaceWith()))
			{
				warnOfACharacterInUse("Replace with character already exists");
				return false;
			}
			edited.setReplaceWith(rule.getReplaceWith());
			edited.setIndexes(rule.getIndexes());
			edited.setOperation(rule.getOperation());
			getModelObject().getTableModel().fireTableDataChanged();
		}
		return true;
	}

	/** Puts a new rule into the table; false when it was refused */
	private boolean add(final ObfuscationOperationRule<Character, Character> rule)
	{
		if (getModelObject().getTableModel().toMap().containsKey(rule.getCharacter()))
		{
			warnOfACharacterInUse("Original character already exists");
			return false;
		}
		if (isReplacement(rule.getReplaceWith()))
		{
			warnOfACharacterInUse("Replace with character already exists");
			return false;
		}
		getModelObject().getTableModel().add(RuleTableRow.of(rule.getCharacter(), rule));
		return true;
	}

	private boolean isReplacement(final Character character)
	{
		return getModelObject().getTableModel().toMap().values().stream()
			.anyMatch(rule -> character.equals(rule.getReplaceWith()));
	}

	private void emptyTheForm()
	{
		getModelObject().setProccessMode(ModeContext.CREATE);
		simpleRulePanel.getTxtOriginalChar().setText("");
		simpleRulePanel.getTxtRelpaceWith().setText("");
		simpleRulePanel.getTxtIndexes().setText("");
		simpleRulePanel.getCmbOperation().setSelectedIndex(0);
		simpleRulePanel.revalidate();

		simpleRuleTablePanel.getTblKeyRules().setModel(getModelObject().getTableModel());
		simpleRuleTablePanel.revalidate();
	}

	private void warnOfACharacterInUse(final String title)
	{
		warn(title, "Please choose a character that is not in use. <br><br> "
			+ "<p>Disentangle process can not be executed if same characters exists");
	}

	private void warnOfAnIndexThatIsNone(final String index)
	{
		OwnedDialogs.tell(this,
			ObfuscationMessages.format("obfuscation.operation.rule.dialog.index.message",
				"{0} is not a position in a text. Write whole numbers from 0 to {1},\n"
					+ "separated by commas, or leave the field empty.",
				index, String.valueOf(Integer.MAX_VALUE)),
			ObfuscationMessages.getString("obfuscation.operation.rule.dialog.index.title",
				"Index is not a position"),
			JOptionPane.WARNING_MESSAGE);
	}

	private void warn(final String title, final String sentence)
	{
		JOptionPane.showMessageDialog(this,
			"<html><body width='350'><h2>" + title + "</h2><p> " + sentence, title,
			JOptionPane.WARNING_MESSAGE);
	}

	protected void onDecrypt(final ActionEvent actionEvent)
	{
		BiMap<Character, ObfuscationOperationRule<Character, Character>> biMap = getModelObject()
			.getTableModel().toBiMap();
		if (EmptyRuleTable.isRefused(this, biMap))
		{
			return;
		}
		String text = getEnDecryptPanel().getModelObject().getRightContent();
		// the same method the command line uses; the deprecated disentangleImproved gave a wrong
		// text back for an operated rule table (#884) and goes with mystic-crypt 14.0
		String disentangled = ObfuscatorExtensions.disentangle(biMap, text);
		getEnDecryptPanel().getTxtToEncrypt().setText(disentangled);
		getEnDecryptPanel().getTxtEncrypted().setText("");
	}

	protected void onEditObfuscationOperationRule(
		ObfuscationOperationRule<Character, Character> selected)
	{
		simpleRulePanel.onEditObfuscationOperationRule(selected);
	}

	protected void onEncrypt(final ActionEvent actionEvent)
	{
		final String toObfuscatedString = getEnDecryptPanel().getModelObject().getLeftContent();
		BiMap<Character, ObfuscationOperationRule<Character, Character>> biMap = getModelObject()
			.getTableModel().toBiMap();
		if (EmptyRuleTable.isRefused(this, biMap))
		{
			return;
		}
		final String result = ObfuscatorExtensions.obfuscateWith(biMap, toObfuscatedString);
		getEnDecryptPanel().getTxtEncrypted().setText(result);
		getEnDecryptPanel().getTxtToEncrypt().setText("");
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();
		simpleRulePanel = new ObfuscationOperationRulePanel(getModel())
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onAdd(final ActionEvent actionEvent)
			{
				OperationRulePanel.this.onAdd(actionEvent);
			}

		};
		simpleRuleTablePanel = new ObfuscationOperationRuleTablePanel(getModel())
		{
			@Override
			protected void onEditObfuscationOperationRule(
				ObfuscationOperationRule<Character, Character> selected)
			{
				OperationRulePanel.this.onEditObfuscationOperationRule(selected);
			}
		};

		enDecryptPanel = new EnDecryptPanel()
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onDecrypt(final ActionEvent actionEvent)
			{
				OperationRulePanel.this.onDecrypt(actionEvent);
			}

			@Override
			protected void onEncrypt(final ActionEvent actionEvent)
			{
				OperationRulePanel.this.onEncrypt(actionEvent);
			}
		};
		enDecryptPanel.getBtnEncrypt().setText("Obfuscate >");
		enDecryptPanel.getBtnDecrypt().setText("< Disentangle");
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeMigLayout();
	}

	/**
	 * Lays this tool window out with the shared form: the rule editor on top, the table of rules
	 * taking the height the window has left, and the obfuscate / disentangle panel under it
	 */
	protected void onInitializeMigLayout()
	{
		setLayout(ToolForm.newLayout());
		add(simpleRulePanel, ToolForm.WIDE);
		add(simpleRuleTablePanel, ToolForm.GROWING);
		add(enDecryptPanel, ToolForm.WIDE);
	}

}
