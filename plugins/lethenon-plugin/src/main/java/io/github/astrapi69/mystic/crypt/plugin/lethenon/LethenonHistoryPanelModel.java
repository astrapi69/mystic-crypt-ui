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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.util.List;
import java.util.Optional;

/**
 * The state of {@link LethenonHistoryPanel}, in one object rather than scattered across its widgets
 * (architecture.md: every panel holds its state in a model): the files it reads, the sentence that
 * answers, the lines of the table and the one that is chosen in it.
 */
public class LethenonHistoryPanelModel
{

	private String chainFile = "";

	private String walletFile = "";

	private String answer = "";

	private List<HistoryRow> rows = List.of();

	private HistoryRow chosen;

	private String chainChecked = "";

	private boolean detailsShown;

	private String resultText = " ";

	public String getChainFile()
	{
		return chainFile;
	}

	public void setChainFile(final String chainFile)
	{
		this.chainFile = chainFile;
	}

	public String getWalletFile()
	{
		return walletFile;
	}

	public void setWalletFile(final String walletFile)
	{
		this.walletFile = walletFile;
	}

	/** @return the sentence that answers what the window was opened for, empty before an answer */
	public String getAnswer()
	{
		return answer;
	}

	public void setAnswer(final String answer)
	{
		this.answer = answer;
	}

	/** @return the lines of the table, the newest first */
	List<HistoryRow> getRows()
	{
		return rows;
	}

	void setRows(final List<HistoryRow> rows)
	{
		this.rows = List.copyOf(rows);
	}

	/** @return the line chosen in the table, empty while none is */
	Optional<HistoryRow> getChosen()
	{
		return Optional.ofNullable(chosen);
	}

	void setChosen(final HistoryRow chosen)
	{
		this.chosen = chosen;
	}

	/** @return how many blocks, transfers and signatures the replay checked */
	public String getChainChecked()
	{
		return chainChecked;
	}

	public void setChainChecked(final String chainChecked)
	{
		this.chainChecked = chainChecked;
	}

	/** @return whether "Show details" is open */
	public boolean isDetailsShown()
	{
		return detailsShown;
	}

	public void setDetailsShown(final boolean detailsShown)
	{
		this.detailsShown = detailsShown;
	}

	/** Forgets every value of the last answer, so nothing of it outlives a failed attempt */
	public void clearAnswer()
	{
		answer = "";
		rows = List.of();
		chosen = null;
		chainChecked = "";
	}

	public String getResultText()
	{
		return resultText;
	}

	public void setResultText(final String resultText)
	{
		this.resultText = resultText;
	}
}
