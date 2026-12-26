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
package io.github.astrapi69.mystic.crypt.plugin.conversion.wizard;

import io.github.astrapi69.design.pattern.state.wizard.model.BaseWizardStateMachineModel;
import io.github.astrapi69.model.api.IModel;
import io.github.astrapi69.mystic.crypt.plugin.conversion.ConversionMessages;
import io.github.astrapi69.swing.wizard.AbstractWizardPanel;
import io.github.astrapi69.swing.wizard.BaseWizardContentPanel;

/**
 * The conversion wizard itself: three steps (Source, Target, Review) walked through the same
 * {@code BaseWizardStateMachineModel}/{@code AbstractWizardPanel} machinery the host certificate
 * wizard runs on. Mirrors {@code CertificateWizardPanel} exactly - application-specific behavior
 * (refreshing the Target/Review steps, converting the file on Finish) is added by whoever opens the
 * wizard, through an anonymous subclass, the same split the certificate wizard uses.
 */
public class ConversionWizardPanel extends AbstractWizardPanel<ConversionWizardModel>
{

	private static final long serialVersionUID = 1L;

	public ConversionWizardPanel(IModel<ConversionWizardModel> model)
	{
		super(model);
	}

	@Override
	protected void onInitializeComponents()
	{
		BaseWizardStateMachineModel<ConversionWizardModel> stateMachineModel = BaseWizardStateMachineModel
			.<ConversionWizardModel> builder().currentState(ConversionWizardState.SOURCE)
			.modelObject(getModelObject()).build();
		setStateMachine(stateMachineModel);
		super.onInitializeComponents();
	}

	@Override
	protected BaseWizardContentPanel<ConversionWizardModel> newWizardContentPanel(
		IModel<BaseWizardStateMachineModel<ConversionWizardModel>> model)
	{
		return new ConversionWizardContentPanel(model);
	}

	/**
	 * The size this wizard needs to show any of its steps without scrolling, so the window is
	 * opened once at a size that fits all of them
	 *
	 * @return the size, navigation included
	 */
	public java.awt.Dimension preferredSizeForEveryStep()
	{
		java.awt.Dimension content = getWizardContentPanel()instanceof ConversionWizardContentPanel conversionContent
			? conversionContent.preferredSizeForEveryStep()
			: getWizardContentPanel().getPreferredSize();
		java.awt.Dimension navigation = getNavigationPanel().getPreferredSize();
		return new java.awt.Dimension(Math.max(content.width, navigation.width),
			content.height + navigation.height);
	}

	@Override
	protected void onAfterInitializeComponents()
	{
		super.onAfterInitializeComponents();
		nameTheButtons();
		updateButtonState();
	}

	/** The library names the buttons in English only */
	private void nameTheButtons()
	{
		getNavigationPanel().getBtnPrevious()
			.setText(ConversionMessages.getString("conversion.wizard.button.previous", "Previous"));
		getNavigationPanel().getBtnNext()
			.setText(ConversionMessages.getString("conversion.wizard.button.next", "Next"));
		getNavigationPanel().getBtnCancel()
			.setText(ConversionMessages.getString("conversion.wizard.button.cancel", "Cancel"));
		getNavigationPanel().getBtnFinish()
			.setText(ConversionMessages.getString("conversion.wizard.button.finish", "Finish"));
	}

	protected void onCancel()
	{
		getStateMachine().cancel();
		// from here application specific behavior...
	}

	protected void onFinish()
	{
		getStateMachine().finish();
		// application-specific behavior is provided by whoever opens the wizard (it overrides this
		// method to convert the file and close its dialog)
	}

}
