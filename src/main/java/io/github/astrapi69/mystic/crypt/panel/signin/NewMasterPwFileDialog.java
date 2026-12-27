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

import java.awt.*;
import java.awt.event.ActionEvent;

import javax.swing.*;

import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.ui.screen.CentredPanelDialog;

public class NewMasterPwFileDialog extends CentredPanelDialog<MasterPwFileModelBean>
{
	/**
	 * The title of this dialog, in the language of the run
	 *
	 * @return the title
	 */
	public static String dialogTitle()
	{
		return Messages.getString("signin.create.dialog.title", "Create your master key");
	}

	public NewMasterPwFileDialog(Frame owner, String title, boolean modal,
		IModel<MasterPwFileModelBean> model)
	{
		super(owner, title, modal, model);
	}

	protected JPanel newContent(IModel<MasterPwFileModelBean> model)
	{
		return new NewMasterPwFilePanel(model)
		{
			@Override
			protected void onOk(ActionEvent actionEvent)
			{
				super.onOk(actionEvent);
				NewMasterPwFileDialog.this.onOk(actionEvent);
			}

			@Override
			protected void onCancel(ActionEvent actionEvent)
			{
				super.onCancel(actionEvent);
				NewMasterPwFileDialog.this.onCancel(actionEvent);
			}
		};
	}

	protected void onOk(ActionEvent actionEvent)
	{
		NewMasterPwFileDialog.this.dispose();
	}

	protected void onCancel(ActionEvent actionEvent)
	{
		NewMasterPwFileDialog.this.dispose();
	}
}
