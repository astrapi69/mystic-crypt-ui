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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

/**
 * What the window with the steps of a release key holds
 */
public class KeyStepsPanelModel
{

	/** What the steps are taken for */
	private KeyOccasion occasion = KeyOccasion.LATER_EXPIRY;

	/** The place of the chosen step among those of the occasion, 0 for the first one */
	private int step;

	/**
	 * Gets what the steps are taken for
	 *
	 * @return what the steps are taken for
	 */
	public KeyOccasion getOccasion()
	{
		return occasion;
	}

	/**
	 * Sets what the steps are taken for
	 *
	 * @param occasion
	 *            what the steps are taken for
	 */
	public void setOccasion(final KeyOccasion occasion)
	{
		this.occasion = occasion;
	}

	/**
	 * Gets the place of the chosen step among those of the occasion
	 *
	 * @return the place of the chosen step, 0 for the first one
	 */
	public int getStep()
	{
		return step;
	}

	/**
	 * Sets the place of the chosen step among those of the occasion
	 *
	 * @param step
	 *            the place of the chosen step, 0 for the first one
	 */
	public void setStep(final int step)
	{
		this.step = step;
	}

	/**
	 * The chosen step
	 *
	 * @return the step at the chosen place
	 */
	KeyStep chosenStep()
	{
		return occasion.steps().get(step);
	}
}
