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
package io.github.astrapi69.mystic.crypt.plugin.password;


import javax.swing.*;

import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.mystic.crypt.plugin.api.TextAsWritten;
import io.github.astrapi69.mystic.crypt.plugin.api.ToolForm;
import io.github.astrapi69.mystic.crypt.pw.PasswordEncryptor;
import io.github.astrapi69.swing.model.component.JMComboBox;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import io.github.astrapi69.swing.model.component.JMTextArea;

/**
 * Tool panel: hash a password with Argon2id or PBKDF2 and verify a password against the produced
 * hash. Hashing and verification are delegated to the mystic-crypt {@link PasswordEncryptor}.
 * <p>
 * Every component is bound to {@link PasswordHashPanelModel}, so a button reads what the user
 * entered from the model instead of out of the widgets.
 */
public class PasswordHashPanel extends JPanel
{

	private static final long serialVersionUID = 1L;
	/** The memory hard algorithm, the one to prefer */
	public static final String ARGON2ID = "Argon2id";

	/** The classical alternative, for a system that has to stay interoperable */
	public static final String PBKDF2 = "PBKDF2";

	/** The width below which a text input is no longer usable */
	private static final int MINIMUM_INPUT_WIDTH = 160;

	private final transient PasswordEncryptor passwordEncryptor = PasswordEncryptor.getInstance();

	/** Everything the user typed or chose; every component below writes into it */
	private final transient PasswordHashPanelModel modelObject = new PasswordHashPanelModel();

	private final JMComboBox<String, ComboBoxModel<String>> cmbAlgorithm = new JMComboBox<>(
		PasswordHashSupport.algorithms().toArray(new String[0]));
	private final JMPasswordField txtPassword = new JMPasswordField(24);
	private final JMTextArea txtHash = new JMTextArea(3, 40);
	private final JMPasswordField txtVerifyPassword = new JMPasswordField(24);
	private final JLabel lblResult = TextAsWritten.label(" ");
	private final JLabel lblAbout = new JLabel(" ");

	public PasswordHashPanel()
	{
		// one layout for every tool window, so this one looks like the one next to it: labels in a
		// narrow right aligned column, fields taking the width, the hash taking the height that is
		// left, buttons under what they act on
		super(ToolForm.newLayout());
		cmbAlgorithm.setName("cmbAlgorithm");
		// the tool starts with what the user configured in the settings dialog; the combo box takes
		// that from the model when it is bound to it
		modelObject.setAlgorithm(PasswordHashSettingsContribution.algorithm());
		bindComponents();
		lblAbout.setName("lblAbout");
		lblAbout.setText(PasswordHashSupport.describe(modelObject.getAlgorithm()));
		cmbAlgorithm.addActionListener(
			event -> lblAbout.setText(PasswordHashSupport.describe(modelObject.getAlgorithm())));
		txtPassword.setName("txtPassword");
		txtHash.setName("txtHash");
		txtHash.setEditable(true);
		txtHash.setLineWrap(true);
		txtHash.setWrapStyleWord(false);
		txtVerifyPassword.setName("txtVerifyPassword");
		lblResult.setName("lblResult");
		showResult(modelObject.getResultMessage());

		ToolForm.sized(txtPassword);
		ToolForm.sized(txtVerifyPassword);

		cmbAlgorithm.setToolTipText(PasswordHashMessages.getString("passwordhash.tooltip.algorithm",
			"the algorithm used to hash the password below - the line under it explains the "
				+ "tradeoff"));
		txtPassword.setToolTipText(PasswordHashMessages.getString("passwordhash.tooltip.password",
			"the password to hash"));
		txtHash.setToolTipText(PasswordHashMessages.getString("passwordhash.tooltip.hash",
			"the computed hash - or paste one here to verify a password against it"));
		txtVerifyPassword
			.setToolTipText(PasswordHashMessages.getString("passwordhash.tooltip.verify.password",
				"the password to check against the hash above"));

		JButton btnHash = new JButton(
			PasswordHashMessages.getString("passwordhash.button.hash", "Hash"));
		btnHash.setName("btnHash");
		btnHash.addActionListener(event -> onHash());
		btnHash.setToolTipText(PasswordHashMessages.getString("passwordhash.tooltip.hash.button",
			"hashes the password above with the selected algorithm"));
		JButton btnVerify = new JButton(
			PasswordHashMessages.getString("passwordhash.button.verify", "Verify"));
		btnVerify.setName("btnVerify");
		btnVerify.addActionListener(event -> onVerify());
		btnVerify
			.setToolTipText(PasswordHashMessages.getString("passwordhash.tooltip.verify.button",
				"checks the password below against the hash above - the algorithm is read from the "
					+ "hash itself"));

		add(new JLabel(
			PasswordHashMessages.getString("passwordhash.label.algorithm", "Algorithm:")));
		add(cmbAlgorithm, ToolForm.FIELD);
		add(lblAbout, ToolForm.WIDE);

		add(new JLabel(PasswordHashMessages.getString("passwordhash.label.password", "Password:")));
		add(txtPassword, ToolForm.FIELD);
		add(ToolForm.buttons(btnHash), ToolForm.BUTTON_ROW);

		add(new JLabel(PasswordHashMessages.getString("passwordhash.label.hash", "Hash:")),
			"aligny top");
		add(ToolForm.scrolled(txtHash), "grow, push");

		add(new JSeparator(), ToolForm.WIDE);

		add(new JLabel(PasswordHashMessages.getString("passwordhash.label.verify.password",
			"Verify password:")));
		add(txtVerifyPassword, ToolForm.FIELD);
		add(ToolForm.buttons(btnVerify), ToolForm.BUTTON_ROW);
		add(lblResult, ToolForm.RESULT_LINE);
	}

	/**
	 * Binds every component to the model, so that each edit lands in the model and the model is
	 * what the buttons read - the components carry the values the model already holds
	 */
	private void bindComponents()
	{
		cmbAlgorithm
			.setPropertyModel(LambdaModel.of(modelObject::getAlgorithm, modelObject::setAlgorithm));
		txtPassword
			.setPropertyModel(LambdaModel.of(modelObject::getPassword, modelObject::setPassword));
		txtHash.setPropertyModel(LambdaModel.of(modelObject::getHash, modelObject::setHash));
		txtVerifyPassword.setPropertyModel(
			LambdaModel.of(modelObject::getVerifyPassword, modelObject::setVerifyPassword));
	}

	/**
	 * The state of this panel: the algorithm, the two passwords, the hash and what the panel last
	 * said about what it did
	 *
	 * @return the model every component of this panel is bound to
	 */
	public PasswordHashPanelModel getModelObject()
	{
		return modelObject;
	}

	/**
	 * The message shown at the bottom of the panel
	 *
	 * @return what the panel last said about what it did
	 */
	public String getResultText()
	{
		return lblResult.getText();
	}

	private void onHash()
	{
		try
		{
			String algorithm = modelObject.getAlgorithm();
			long started = System.currentTimeMillis();
			txtHash.setText(PasswordHashSupport.hash(algorithm, modelObject.getPassword()));
			long took = System.currentTimeMillis() - started;
			txtHash.setCaretPosition(0);
			String cost = PasswordHashSupport.costOf(modelObject.getHash());
			showResult(cost.isEmpty()
				? PasswordHashMessages.format("passwordhash.result.hashed", "{0} took {1} ms",
					algorithm, String.valueOf(took))
				: PasswordHashMessages.format("passwordhash.result.hashed.at.cost",
					"{0} took {1} ms at {2}", algorithm, String.valueOf(took), cost));
		}
		catch (Exception exception)
		{
			txtHash.setText("");
			showResult(PasswordHashMessages.format("passwordhash.result.not.hashed",
				"not hashed: {0}", message(exception)));
		}
	}

	private void onVerify()
	{
		String encodedHash = modelObject.getHash();
		if (encodedHash.isBlank())
		{
			showResult(PasswordHashMessages.getString("passwordhash.result.no.hash",
				"hash a password first"));
			return;
		}
		// which algorithm made the hash is read out of the hash, so a value pasted in is checked
		// correctly whatever the combo box happens to show
		String algorithm = PasswordHashSupport.algorithmOf(encodedHash);
		if (algorithm == null)
		{
			showResult(PasswordHashMessages.getString("passwordhash.result.unknown.hash",
				"this does not look like a hash any of these algorithms made"));
			return;
		}
		boolean matches = PasswordHashSupport.verify(modelObject.getVerifyPassword(), encodedHash);
		showResult(matches
			? PasswordHashMessages.format("passwordhash.result.matches", "matches ({0})", algorithm)
			: PasswordHashMessages.getString("passwordhash.result.does.not.match",
				"does not match"));
	}

	/**
	 * Keeps the message in the model and shows it at the bottom of the panel
	 *
	 * @param resultMessage
	 *            what the panel has to say about what it did
	 */
	private void showResult(String resultMessage)
	{
		modelObject.setResultMessage(resultMessage);
		lblResult.setText(modelObject.getResultMessage());
	}

	private static String message(Exception exception)
	{
		return exception.getMessage() != null
			? exception.getMessage()
			: exception.getClass().getSimpleName();
	}


}
