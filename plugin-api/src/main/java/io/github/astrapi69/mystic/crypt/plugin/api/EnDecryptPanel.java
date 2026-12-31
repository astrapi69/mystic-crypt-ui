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
package io.github.astrapi69.mystic.crypt.plugin.api;

import java.awt.event.ActionEvent;

import javax.swing.GroupLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.LayoutStyle;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.model.component.JMTextArea;

/**
 * Two text areas side by side, the text to encrypt and the encrypted text, with the buttons that
 * lead from one to the other. A window overrides {@link #onEncrypt(ActionEvent)} and
 * {@link #onDecrypt(ActionEvent)}, which do nothing here.
 * <p>
 * Both text areas are bound to the model of this panel: the left side of the pair carries the text
 * to encrypt, the right side the encrypted text. A callback that encrypts or decrypts therefore
 * reads what the user entered from {@link #getModelObject()} and not out of the widgets.
 */
public class EnDecryptPanel extends BasePanel<EnDecryptTexts>
{

	private static final long serialVersionUID = 1L;

	/** Leads from the encrypted text back to the text */
	private JButton btnDecrypt;

	/** Leads from the text to the encrypted text */
	private JButton btnEncrypt;

	/** Names the text area on the right */
	private JLabel lblEncrypted;

	/** Names the text area on the left */
	private JLabel lblToEncrypt;

	/**
	 * Says why encrypting and decrypting are out of reach, visibly - a disabled button that only
	 * explains itself on hover reads as broken until someone thinks to hover it (#189)
	 */
	private JLabel lblReason;

	/** Scrolls the text area on the right */
	private JScrollPane scpEncrypted;

	/** Scrolls the text area on the left */
	private JScrollPane scpToEncrypt;

	/** The encrypted text, bound to the right text of the model */
	private JMTextArea txtEncrypted;

	/** The text to encrypt, bound to the left text of the model */
	private JMTextArea txtToEncrypt;

	/**
	 * Creates the panel with two empty texts
	 */
	public EnDecryptPanel()
	{
		this(BaseModel.of(new EnDecryptTexts("", "")));
	}

	/**
	 * Creates the panel over the given texts
	 *
	 * @param model
	 *            the model that holds both texts
	 */
	public EnDecryptPanel(final IModel<EnDecryptTexts> model)
	{
		super(model);
	}

	private void initializeComponents()
	{
		lblToEncrypt = new JLabel();
		scpToEncrypt = new JScrollPane();
		txtToEncrypt = new JMTextArea();
		btnEncrypt = new JButton();
		btnDecrypt = new JButton();
		scpEncrypted = new JScrollPane();
		txtEncrypted = new JMTextArea();
		lblEncrypted = new JLabel();
		lblReason = new JLabel(" ");

		lblToEncrypt
			.setText(PluginApiMessages.getString("endecrypt.label.to.encrypt", "Text to encrypt"));

		// stable component names for UI tests (AssertJ-Swing lookups by name); this panel is
		// shared by the obfuscation and keygen plugins, which drive it through these names
		txtToEncrypt.setName("txtToEncrypt");
		txtEncrypted.setName("txtEncrypted");
		btnEncrypt.setName("btnEncrypt");
		btnDecrypt.setName("btnDecrypt");
		lblReason.setName("lblReason");

		bindToModel();

		txtToEncrypt.setColumns(20);
		txtToEncrypt.setRows(5);
		scpToEncrypt.setViewportView(txtToEncrypt);

		btnEncrypt.setText(PluginApiMessages.getString("endecrypt.button.encrypt", "Encrypt >"));
		btnEncrypt.addActionListener(actionEvent -> onEncrypt(actionEvent));

		btnDecrypt.setText(PluginApiMessages.getString("endecrypt.button.decrypt", "< Decrypt"));
		btnDecrypt.addActionListener(actionEvent -> onDecrypt(actionEvent));

		followTheContentOf(txtToEncrypt);
		followTheContentOf(txtEncrypted);
		updateButtonState();

		txtEncrypted.setColumns(20);
		txtEncrypted.setRows(5);
		scpEncrypted.setViewportView(txtEncrypted);

		lblEncrypted
			.setText(PluginApiMessages.getString("endecrypt.label.encrypted", "Encrypted text"));

	}

	/**
	 * Whether this panel is in a state where encrypting and decrypting can work at all. False puts
	 * both buttons out of reach, whatever the text areas contain.
	 */
	private boolean enDecryptAvailable = true;

	/** What to tell the user while the buttons are out of reach */
	private String unavailableReason;

	/**
	 * Says whether encrypting and decrypting are possible at all right now, and why not when they
	 * are not.
	 * <p>
	 * A button that is offered and then answers with a message box has already wasted the click.
	 * The owner of this panel knows what it can serve - only an RSA key pair carries the hex
	 * encrypt/decrypt demo, for instance - and says so here, so the buttons are simply out of reach
	 * with the reason on them.
	 *
	 * @param available
	 *            true if both buttons may be used once there is text for them
	 * @param reason
	 *            what to show on a button that is out of reach, ignored when available
	 */
	public void setEnDecryptAvailable(final boolean available, final String reason)
	{
		this.enDecryptAvailable = available;
		this.unavailableReason = reason;
		updateButtonState();
	}

	/**
	 * Keeps the buttons in step with what the given text area holds
	 *
	 * @param textArea
	 *            the text area whose content decides whether its button has anything to work on
	 */
	private void followTheContentOf(final JMTextArea textArea)
	{
		textArea.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void changedUpdate(final DocumentEvent documentEvent)
			{
				updateButtonState();
			}

			@Override
			public void insertUpdate(final DocumentEvent documentEvent)
			{
				updateButtonState();
			}

			@Override
			public void removeUpdate(final DocumentEvent documentEvent)
			{
				updateButtonState();
			}
		});
	}

	/**
	 * A button is usable when this panel can do the job at all and there is text for it to work on;
	 * otherwise it is out of reach and carries the reason
	 */
	private void updateButtonState()
	{
		btnEncrypt.setEnabled(enDecryptAvailable && 0 < txtToEncrypt.getDocument().getLength());
		btnDecrypt.setEnabled(enDecryptAvailable && 0 < txtEncrypted.getDocument().getLength());
		btnEncrypt.setToolTipText(enDecryptAvailable ? null : unavailableReason);
		btnDecrypt.setToolTipText(enDecryptAvailable ? null : unavailableReason);
		lblReason.setText(enDecryptAvailable ? " " : unavailableReason);
		lblReason.setToolTipText(enDecryptAvailable ? null : unavailableReason);
	}

	/**
	 * Binds both text areas to the model of this panel, so that every edit lands in the model and
	 * the model is what an encrypt or decrypt callback reads: the left side of the pair carries the
	 * text to encrypt, the right side the encrypted text
	 */
	private void bindToModel()
	{
		txtToEncrypt.setPropertyModel(LambdaModel.of(getModel(), EnDecryptTexts::getLeftContent,
			EnDecryptTexts::setLeftContent));
		txtEncrypted.setPropertyModel(LambdaModel.of(getModel(), EnDecryptTexts::getRightContent,
			EnDecryptTexts::setRightContent));
	}

	/**
	 * Called when the user presses the button that decrypts. The text is the right one of
	 * {@link #getModelObject()}. Does nothing here
	 *
	 * @param actionEvent
	 *            the click
	 */
	protected void onDecrypt(final ActionEvent actionEvent)
	{
	}

	/**
	 * Called when the user presses the button that encrypts. The text is the left one of
	 * {@link #getModelObject()}. Does nothing here
	 *
	 * @param actionEvent
	 *            the click
	 */
	protected void onEncrypt(final ActionEvent actionEvent)
	{
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();
		initializeComponents();
	}

	private void initializeGroupLayout()
	{
		final GroupLayout layout = new GroupLayout(this);
		this.setLayout(layout);

		layout.setHorizontalGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
			.addGroup(layout.createSequentialGroup().addContainerGap()
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
					.addComponent(lblToEncrypt, GroupLayout.PREFERRED_SIZE, 381,
						GroupLayout.PREFERRED_SIZE)
					.addComponent(scpToEncrypt, GroupLayout.PREFERRED_SIZE, 500,
						GroupLayout.PREFERRED_SIZE))
				.addGap(39, 39, 39)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING, false)
					.addComponent(btnDecrypt, GroupLayout.DEFAULT_SIZE, 167, Short.MAX_VALUE)
					.addComponent(btnEncrypt, GroupLayout.DEFAULT_SIZE, GroupLayout.DEFAULT_SIZE,
						Short.MAX_VALUE))
				.addPreferredGap(LayoutStyle.ComponentPlacement.RELATED, 36, Short.MAX_VALUE)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
					.addComponent(scpEncrypted, GroupLayout.PREFERRED_SIZE, 500,
						GroupLayout.PREFERRED_SIZE)
					.addComponent(lblEncrypted, GroupLayout.PREFERRED_SIZE, 381,
						GroupLayout.PREFERRED_SIZE))
				.addGap(26, 26, 26))
			// the reason has a row of its own under both text areas, as wide as the panel. Neither
			// its minimum nor its preferred width comes from the text, so a longer wording cannot
			// widen the form
			.addGroup(layout.createSequentialGroup().addContainerGap()
				.addComponent(lblReason, 0, 0, Short.MAX_VALUE).addGap(26, 26, 26)));
		layout.setVerticalGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
			.addGroup(layout.createSequentialGroup().addGap(31, 31, 31)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.BASELINE)
					.addComponent(lblToEncrypt, GroupLayout.PREFERRED_SIZE, 31,
						GroupLayout.PREFERRED_SIZE)
					.addComponent(lblEncrypted, GroupLayout.PREFERRED_SIZE, 31,
						GroupLayout.PREFERRED_SIZE))
				.addPreferredGap(LayoutStyle.ComponentPlacement.RELATED)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING, false)
					.addGroup(layout.createSequentialGroup().addComponent(btnEncrypt)
						.addGap(90, 90, 90).addComponent(btnDecrypt))
					.addComponent(scpEncrypted).addComponent(scpToEncrypt))
				.addPreferredGap(LayoutStyle.ComponentPlacement.RELATED).addComponent(lblReason)
				.addContainerGap(40, Short.MAX_VALUE)));
	}


	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		initializeGroupLayout();
	}

	/**
	 * The button that decrypts
	 *
	 * @return the button
	 */
	public JButton getBtnDecrypt()
	{
		return btnDecrypt;
	}

	/**
	 * The button that encrypts
	 *
	 * @return the button
	 */
	public JButton getBtnEncrypt()
	{
		return btnEncrypt;
	}

	/**
	 * The label that says why encrypting and decrypting are out of reach
	 *
	 * @return the label, with a blank text while they are not
	 */
	public JLabel getLblReason()
	{
		return lblReason;
	}

	/**
	 * The text area of the encrypted text
	 *
	 * @return the text area on the right
	 */
	public JMTextArea getTxtEncrypted()
	{
		return txtEncrypted;
	}

	/**
	 * The text area of the text to encrypt
	 *
	 * @return the text area on the left
	 */
	public JMTextArea getTxtToEncrypt()
	{
		return txtToEncrypt;
	}

	JScrollPane getScpEncrypted()
	{
		return scpEncrypted;
	}

	JScrollPane getScpToEncrypt()
	{
		return scpToEncrypt;
	}

}
