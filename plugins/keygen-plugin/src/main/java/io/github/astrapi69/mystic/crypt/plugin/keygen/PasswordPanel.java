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
package io.github.astrapi69.mystic.crypt.plugin.keygen;

import io.github.astrapi69.model.BaseModel;
import io.github.astrapi69.model.LambdaModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.swing.base.BasePanel;
import io.github.astrapi69.swing.model.component.JMPasswordField;
import lombok.Getter;

/**
 * The panel that asks for a password and its repetition before a private key is written encrypted.
 * <p>
 * Both fields are bound to the {@link PasswordBean} of this panel, so the caller of the dialog
 * reads what was typed from the model instead of out of the fields.
 */
@Getter
public class PasswordPanel extends BasePanel<PasswordBean>
{

	private static final long serialVersionUID = 1L;
	private javax.swing.JLabel lblPassword;
	private javax.swing.JLabel lblRepeatPassword;
	private JMPasswordField txtPassword;
	private JMPasswordField txtRepeatPassword;

	public PasswordPanel()
	{
		this(BaseModel.of(PasswordBean.builder().build()));
	}

	public PasswordPanel(final IModel<PasswordBean> model)
	{
		super(model);
	}

	@Override
	protected void onInitializeComponents()
	{
		super.onInitializeComponents();
		lblPassword = new javax.swing.JLabel();
		txtPassword = new JMPasswordField();
		// stable component names for UI tests, the way every other panel in this application names
		// what a test has to reach
		txtPassword.setName("txtPassword");
		lblRepeatPassword = new javax.swing.JLabel();
		txtRepeatPassword = new JMPasswordField();
		txtRepeatPassword.setName("txtRepeatPassword");

		// a password field binds to a character array, and the bean is built empty; starting the
		// model with empty arrays keeps a dialog that is closed untouched readable
		getModelObject().setPassword(new char[0]);
		getModelObject().setRepeatPassword(new char[0]);
		bindComponents();

		lblPassword.setText(KeygenMessages.getString("keygen.label.password", "Password"));

		lblRepeatPassword
			.setText(KeygenMessages.getString("keygen.label.repeat.password", "Repeat password"));

		txtPassword.setToolTipText(KeygenMessages.getString("keygen.tooltip.password",
			"the password the private key file is encrypted with"));
		txtRepeatPassword.setToolTipText(KeygenMessages.getString("keygen.tooltip.repeat.password",
			"repeat the password to catch a typo before the key is written"));
	}

	/**
	 * Binds both password fields to the model of this panel, so that what was typed is readable
	 * from the model rather than out of the fields
	 */
	private void bindComponents()
	{
		final PasswordBean modelObject = getModelObject();
		txtPassword
			.setPropertyModel(LambdaModel.of(modelObject::getPassword, modelObject::setPassword));
		txtRepeatPassword.setPropertyModel(
			LambdaModel.of(modelObject::getRepeatPassword, modelObject::setRepeatPassword));
	}

	@Override
	protected void onInitializeLayout()
	{
		super.onInitializeLayout();

		final javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
		this.setLayout(layout);
		layout.setHorizontalGroup(
			layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
				.addGroup(layout.createSequentialGroup().addContainerGap()
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
						.addGroup(layout.createSequentialGroup()
							.addComponent(lblPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 200,
								javax.swing.GroupLayout.PREFERRED_SIZE)
							.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
							.addComponent(txtPassword, javax.swing.GroupLayout.PREFERRED_SIZE, 260,
								javax.swing.GroupLayout.PREFERRED_SIZE))
						.addGroup(layout.createSequentialGroup()
							.addComponent(lblRepeatPassword, javax.swing.GroupLayout.PREFERRED_SIZE,
								200, javax.swing.GroupLayout.PREFERRED_SIZE)
							.addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
							.addComponent(txtRepeatPassword, javax.swing.GroupLayout.PREFERRED_SIZE,
								260, javax.swing.GroupLayout.PREFERRED_SIZE)))
					.addContainerGap(18, Short.MAX_VALUE)));
		layout
			.setVerticalGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
				.addGroup(layout.createSequentialGroup().addContainerGap()
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
						.addComponent(lblPassword).addComponent(txtPassword,
							javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addGap(18, 18, 18)
					.addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
						.addComponent(lblRepeatPassword).addComponent(txtRepeatPassword,
							javax.swing.GroupLayout.PREFERRED_SIZE,
							javax.swing.GroupLayout.DEFAULT_SIZE,
							javax.swing.GroupLayout.PREFERRED_SIZE))
					.addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)));
	}

}
