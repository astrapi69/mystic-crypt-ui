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
package io.github.astrapi69.mystic.crypt.plugin.obfuscation.simple;

import java.awt.event.ActionEvent;
import java.util.Map;
import java.util.Optional;

import javax.swing.*;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;

import io.github.astrapi69.crypt.api.obfuscation.Obfuscatable;
import io.github.astrapi69.crypt.data.obfuscation.rule.ObfuscationRule;
import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.obfuscation.simple.SimpleCharacterObfuscator;
import io.github.astrapi69.mystic.crypt.obfuscation.simple.SimpleObfuscatorExtensions;
import io.github.astrapi69.mystic.crypt.panel.keygen.EnDecryptPanel;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.EmptyRuleTable;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ModeContext;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationMessages;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.ObfuscationSettingsContribution;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleRefusal;
import io.github.astrapi69.mystic.crypt.plugin.obfuscation.RuleTableRow;
import io.github.astrapi69.swing.base.BasePanel;
import lombok.Getter;

@Getter
public class RulePanel extends BasePanel<ObfuscationModelBean>
{

	private static final long serialVersionUID = 1L;
	private EnDecryptPanel enDecryptPanel;
	private ObfuscationRulePanel simpleRulePanel;
	private ObfuscationRuleTablePanel simpleRuleTablePanel;

	public RulePanel()
	{
		this(BaseModel.<ObfuscationModelBean> of(ObfuscationModelBean.builder()
			.tableModel(CharacterObfuscationRulesTableModel.builder().build()).build()));
	}

	public RulePanel(final IModel<ObfuscationModelBean> model)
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
		final ObfuscationRulePanelModel typed = simpleRulePanel.getRuleModelObject();
		if (typed.getOriginalCharacter().isEmpty())
		{
			RuleRefusal.originalIsMissing(this);
			return;
		}
		if (typed.getReplaceWith().isEmpty())
		{
			RuleRefusal.replacementIsMissing(this);
			return;
		}
		final ObfuscationRule<Character, Character> rule = ObfuscationRule
			.<Character, Character> builder().character(typed.getOriginalCharacter().charAt(0))
			.replaceWith(typed.getReplaceWith().charAt(0)).build();
		if (isTheEditedRule(rule) ? store(rule) : add(rule))
		{
			emptyTheForm();
		}
	}

	private boolean isTheEditedRule(final ObfuscationRule<Character, Character> rule)
	{
		return getModelObject().getSelected() != null
			&& getModelObject().getSelected().getCharacter().equals(rule.getCharacter())
			&& ModeContext.UPDATE.equals(getModelObject().getProccessMode());
	}

	/** Writes the replacement into the row of the edited rule; false when it was refused */
	private boolean store(final ObfuscationRule<Character, Character> rule)
	{
		final Optional<RuleTableRow<Character, ObfuscationRule<Character, Character>>> row = getModelObject()
			.getTableModel().indexOf(rule.getCharacter());
		if (row.isPresent())
		{
			final ObfuscationRule<Character, Character> edited = row.get().getValue();
			if (!edited.getReplaceWith().equals(rule.getReplaceWith())
				&& isReplacement(rule.getReplaceWith()))
			{
				RuleRefusal.replacementIsInUse(this);
				return false;
			}
			edited.setReplaceWith(rule.getReplaceWith());
			getModelObject().getTableModel().fireTableDataChanged();
		}
		return true;
	}

	/** Puts a new rule into the table; false when it was refused */
	private boolean add(final ObfuscationRule<Character, Character> rule)
	{
		if (getModelObject().getTableModel().toMap().containsKey(rule.getCharacter()))
		{
			RuleRefusal.originalIsInUse(this);
			return false;
		}
		if (isReplacement(rule.getReplaceWith()))
		{
			RuleRefusal.replacementIsInUse(this);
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
		simpleRulePanel.revalidate();

		simpleRuleTablePanel.getTblKeyRules().setModel(getModelObject().getTableModel());
		simpleRuleTablePanel.revalidate();
	}

	protected void onDecrypt(final ActionEvent actionEvent)
	{
		// disentangle the text currently in the encrypted field, NOT the no-arg
		// obfuscator.disentangle() the old code called: that re-obfuscated the key stored at
		// Obfuscate time and undid it, so it always returned the original key, ignored the
		// encrypted field entirely, and threw a NullPointerException when Disentangle was clicked
		// before Obfuscate. This mirrors the (correct) operation variant
		final String obfuscated = getEnDecryptPanel().getModelObject().getRightContent();
		final Map<Character, ObfuscationRule<Character, Character>> keymap = getModelObject()
			.getTableModel().toMap();
		if (EmptyRuleTable.isRefused(this, keymap))
		{
			return;
		}
		final String disentangled = SimpleObfuscatorExtensions.disentangle(HashBiMap.create(keymap),
			obfuscated);
		getEnDecryptPanel().getTxtToEncrypt().setText(disentangled);
		if (ObfuscationSettingsContribution.clearInputAfterRun())
		{
			getEnDecryptPanel().getTxtEncrypted().setText("");
		}
	}

	protected void onEditObfuscationRule(ObfuscationRule<Character, Character> selected)
	{
		simpleRulePanel.onEditObfuscationRule(selected);
	}

	protected void onEncrypt(final ActionEvent actionEvent)
	{
		final String toObfuscatedString = getEnDecryptPanel().getModelObject().getLeftContent();
		final Map<Character, ObfuscationRule<Character, Character>> keymap = getModelObject()
			.getTableModel().toMap();
		if (EmptyRuleTable.isRefused(this, keymap))
		{
			return;
		}
		// create the rule
		BiMap<Character, ObfuscationRule<Character, Character>> biMap = HashBiMap.create(keymap);
		// obfuscate the key
		final Obfuscatable obfuscator = new SimpleCharacterObfuscator(biMap, toObfuscatedString);
		getModelObject().setObfuscator(obfuscator);
		final String result = getModelObject().getObfuscator().obfuscate();
		getEnDecryptPanel().getTxtEncrypted().setText(result);
		if (ObfuscationSettingsContribution.clearInputAfterRun())
		{
			getEnDecryptPanel().getTxtToEncrypt().setText("");
		}
	}

	@SuppressWarnings("serial")
	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();
		simpleRulePanel = new ObfuscationRulePanel(getModel())
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onAdd(final ActionEvent actionEvent)
			{
				RulePanel.this.onAdd(actionEvent);
			}

		};
		simpleRuleTablePanel = new ObfuscationRuleTablePanel(getModel())
		{

			protected void onEditObfuscationRule(ObfuscationRule<Character, Character> selected)
			{
				RulePanel.this.onEditObfuscationRule(selected);
			}
		};

		enDecryptPanel = new EnDecryptPanel()
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected void onDecrypt(final ActionEvent actionEvent)
			{
				RulePanel.this.onDecrypt(actionEvent);
			}

			@Override
			protected void onEncrypt(final ActionEvent actionEvent)
			{
				RulePanel.this.onEncrypt(actionEvent);
			}
		};
		enDecryptPanel.getBtnEncrypt()
			.setText(ObfuscationMessages.getString("obfuscation.button.obfuscate", "Obfuscate >"));
		enDecryptPanel.getBtnDecrypt().setText(
			ObfuscationMessages.getString("obfuscation.button.disentangle", "< Disentangle"));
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
