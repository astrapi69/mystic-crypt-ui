/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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

import java.nio.file.Path;
import java.util.List;

/**
 * Everything the {@link OfflineMediaPanel} holds: the folder of the medium as typed, the report of
 * the last reading, and the working folders of the release-key steps that were on this machine
 * then.
 * <p>
 * The panel binds its field to this object, so what the user typed is readable here at any moment -
 * the Read button does not ask a widget for its content.
 */
public class OfflineMediaPanelModel
{

	/** The folder of the mounted medium as typed or chosen, blank before one is named */
	private String mediumFolderPath = "";

	/** What the last reading gave, nothing read before the first one */
	private MediumReport report = new MediumReport(List.of(), "", false);

	/** The working folders of the release-key steps found at the last reading */
	private List<Path> workingCopies = List.of();

	/**
	 * Gets the folder of the medium as typed
	 *
	 * @return the folder of the medium as typed
	 */
	public String getMediumFolderPath()
	{
		return mediumFolderPath;
	}

	/**
	 * Sets the folder of the medium as typed
	 *
	 * @param mediumFolderPath
	 *            the folder of the medium as typed
	 */
	public void setMediumFolderPath(final String mediumFolderPath)
	{
		this.mediumFolderPath = mediumFolderPath;
	}

	/**
	 * Gets the report of the last reading
	 *
	 * @return the report of the last reading
	 */
	public MediumReport getReport()
	{
		return report;
	}

	/**
	 * Sets the report of the last reading
	 *
	 * @param report
	 *            the report of the last reading
	 */
	public void setReport(final MediumReport report)
	{
		this.report = report;
	}

	/**
	 * Gets the working folders found at the last reading
	 *
	 * @return the working folders of the release-key steps that were on this machine
	 */
	public List<Path> getWorkingCopies()
	{
		return workingCopies;
	}

	/**
	 * Sets the working folders found at the last reading
	 *
	 * @param workingCopies
	 *            the working folders of the release-key steps that are on this machine
	 */
	public void setWorkingCopies(final List<Path> workingCopies)
	{
		this.workingCopies = List.copyOf(workingCopies);
	}
}
