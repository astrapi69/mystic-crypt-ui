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
import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.swing.base.PanelDialog;

public class MasterPwFileDialog extends PanelDialog<MasterPwFileModelBean>
{

	/**
	 * The panel this dialog shows. Assigned while the base class builds the content, so it must not
	 * carry an initializer - one would run after that and wipe it out again.
	 */
	private MasterPwWithApplicationFilePanel signinPanel;

	/**
	 * The title of this dialog, in the language of the run
	 *
	 * @return the title
	 */
	public static String dialogTitle()
	{
		return Messages.getString("signin.dialog.title", "Enter your credentials");
	}

	public MasterPwFileDialog(Frame owner, String title, boolean modal,
		IModel<MasterPwFileModelBean> model)
	{
		super(owner, title, modal, model);
		putTheCaretWhereTypingStarts();
	}

	/**
	 * Gives the dialog its size and puts it in the middle: over its owner when the owner is
	 * showing, on the screen under the pointer when it is not, which is the case at the start,
	 * before the main window has been shown (#63). On a Wayland desktop the desktop puts it there
	 * ({@link ScreenPlacement#centerOverOwner}).
	 * <p>
	 * The place is worked out from the size the dialog has when it is shown. Placed before it got
	 * its size, what sat in the middle of the screen was its upper left corner.
	 *
	 * @param width
	 *            the width of the dialog
	 * @param height
	 *            the height of the dialog
	 */
	public void sizeAndCentre(final int width, final int height)
	{
		setSize(width, height);
		ScreenPlacement.centerOverOwner(this);
	}

	/**
	 * Makes the component the user types into first this window's initial component, so the caret
	 * is there whenever the window takes the focus - when it opens, and again when the user comes
	 * back to it from somewhere else.
	 * <p>
	 * Asking for the focus once while the dialog appears is not enough: the window takes the focus
	 * itself at that moment, and a request on a component that is not showing yet is dropped
	 * without a word. Naming the component in the traversal policy is what actually holds.
	 */
	private void putTheCaretWhereTypingStarts()
	{
		setFocusTraversalPolicy(new LayoutFocusTraversalPolicy()
		{
			@Override
			public Component getDefaultComponent(final Container container)
			{
				return signinPanel.componentToFocus();
			}

			@Override
			public Component getInitialComponent(final Window window)
			{
				return signinPanel.componentToFocus();
			}
		});
	}

	protected JPanel newContent(IModel<MasterPwFileModelBean> model)
	{
		signinPanel = new MasterPwWithApplicationFilePanel(model)
		{
			/**
			 * Only a successful sign-in closes this dialog. A failed one used to close it too, and
			 * since the application frame is shown only after signing in, the user was left with no
			 * window at all - the application looked gone after a typo (#251). The database is read
			 * off the event dispatch thread, so the success arrives after OK has returned (#1053)
			 */
			@Override
			protected void onSignedIn()
			{
				MasterPwFileDialog.this.dispose();
			}

			@Override
			protected void onCancel(ActionEvent actionEvent)
			{
				super.onCancel(actionEvent);
				MasterPwFileDialog.this.dispose();
			}
		};
		return signinPanel;
	}
}
