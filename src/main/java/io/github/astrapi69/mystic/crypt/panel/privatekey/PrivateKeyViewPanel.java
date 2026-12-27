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

import javax.swing.*;

import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.model.component.JMTextArea;
import lombok.Getter;


/**
 * The class {@link PrivateKeyViewPanel}.
 * <p>
 * Both key views are bound to {@link PrivateKeyViewPanelModel}, so the key texts this panel was
 * filled with are readable from the model at any moment and not only out of the two text areas.
 */
@Getter
public class PrivateKeyViewPanel extends BasePanel<PrivateKeyModelBean>
{
	/** The Constant serialVersionUID. */
	private static final long serialVersionUID = 1L;

	private JLabel lblKeySize;
	private JLabel lblKeySizeDisplay;
	private JLabel lblPrivateKey;
	private JLabel lblPublicKey;

	/** Everything this panel shows of the two keys; both text areas write into it */
	private PrivateKeyViewPanelModel panelModelObject;
	private JScrollPane scpPrivateKey;
	private JScrollPane scpPublicKey;
	private JMTextArea txtPrivateKey;
	private JMTextArea txtPublicKey;

	public PrivateKeyViewPanel()
	{
		this(BaseModel.<PrivateKeyModelBean> of(PrivateKeyModelBean.builder().build()));
	}

	public PrivateKeyViewPanel(final IModel<PrivateKeyModelBean> model)
	{
		super(model);
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();
		panelModelObject = new PrivateKeyViewPanelModel();
		lblKeySize = new JLabel();
		lblKeySizeDisplay = new JLabel();
		lblPrivateKey = new JLabel();
		scpPrivateKey = new JScrollPane();
		txtPrivateKey = new JMTextArea();
		lblPublicKey = new JLabel();
		scpPublicKey = new JScrollPane();
		txtPublicKey = new JMTextArea();
		bindToModel();

		lblKeySize.setText(Messages.getString("private.key.label.key.size", "Keysize"));

		lblKeySizeDisplay.setText("");

		lblPrivateKey.setText(Messages.getString("private.key.label.private.key", "Private key"));

		txtPrivateKey.setColumns(20);
		txtPrivateKey.setRows(5);
		scpPrivateKey.setViewportView(txtPrivateKey);

		lblPublicKey.setText(Messages.getString("private.key.label.public.key", "Public key"));

		txtPublicKey.setColumns(20);
		txtPublicKey.setRows(5);
		scpPublicKey.setViewportView(txtPublicKey);

		txtPrivateKey.setEditable(false);
		txtPublicKey.setEditable(false);

		txtPrivateKey.setFont(new Font("monospaced", Font.PLAIN, 12));
		txtPublicKey.setFont(new Font("monospaced", Font.PLAIN, 12));
	}

	/**
	 * Binds both key views to {@link PrivateKeyViewPanelModel}, so that every key text that is put
	 * into a view lands in the model and the model is what anyone else reads the shown keys from
	 */
	private void bindToModel()
	{
		txtPrivateKey.setPropertyModel(LambdaModel.of(panelModelObject::getPrivateKeyText,
			panelModelObject::setPrivateKeyText));
		txtPublicKey.setPropertyModel(
			LambdaModel.of(panelModelObject::getPublicKeyText, panelModelObject::setPublicKeyText));
	}

	protected void onInitializeGroupLayout()
	{
		final GroupLayout layout = new GroupLayout(this);
		this.setLayout(layout);
		layout.setHorizontalGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
			.addGroup(layout.createSequentialGroup().addGap(46, 46, 46)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING, false)
					.addComponent(lblKeySize, GroupLayout.DEFAULT_SIZE, GroupLayout.DEFAULT_SIZE,
						Short.MAX_VALUE)
					.addComponent(lblKeySizeDisplay, GroupLayout.DEFAULT_SIZE, 128,
						Short.MAX_VALUE))
				.addGap(33, 33, 33)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
					.addComponent(lblPrivateKey, GroupLayout.PREFERRED_SIZE, 179,
						GroupLayout.PREFERRED_SIZE)
					.addComponent(scpPrivateKey, GroupLayout.PREFERRED_SIZE, 480,
						GroupLayout.PREFERRED_SIZE))
				.addPreferredGap(LayoutStyle.ComponentPlacement.RELATED, 55, Short.MAX_VALUE)
				.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING)
					.addComponent(scpPublicKey, GroupLayout.PREFERRED_SIZE, 480,
						GroupLayout.PREFERRED_SIZE)
					.addComponent(lblPublicKey, GroupLayout.PREFERRED_SIZE, 165,
						GroupLayout.PREFERRED_SIZE))
				.addGap(48, 48, 48)));
		layout
			.setVerticalGroup(
				layout.createParallelGroup(GroupLayout.Alignment.LEADING)
					.addGroup(layout.createSequentialGroup().addGap(43, 43, 43)
						.addGroup(layout.createParallelGroup(GroupLayout.Alignment.BASELINE)
							.addComponent(lblKeySize).addComponent(lblPrivateKey)
							.addComponent(lblPublicKey))
						.addPreferredGap(LayoutStyle.ComponentPlacement.UNRELATED)
						.addGroup(layout.createParallelGroup(GroupLayout.Alignment.LEADING, false)
							.addComponent(lblKeySizeDisplay)
							.addComponent(scpPrivateKey, GroupLayout.DEFAULT_SIZE, 520,
								Short.MAX_VALUE)
							.addComponent(scpPublicKey))
						.addContainerGap(40, Short.MAX_VALUE)));
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();
		onInitializeGroupLayout();
	}
}
