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

import io.github.astrapi69.lethenon.SignatureSuite;

/**
 * The state of {@link LethenonSendPanel}, in one object rather than scattered across its widgets
 * (architecture.md: every panel holds its state in a model).
 * <p>
 * The answer is kept as the window shows it, one value per field (#604): the sentence that says
 * what was sent and where it waits, the amount, the fee, the recipient and where the transfer
 * waits, and behind "Show details" the number of the transfer from the account and how many
 * transfers wait. A published address is kept as typed, never the one-time destination it gave.
 */
public class LethenonSendPanelModel
{

	private String chainFile = "";

	private String walletFile = "";


	private SignatureSuite suite = SignatureSuite.ED25519;

	private Contact contact = Contact.NOBODY;

	private String recipient = "";

	private String amount = "";

	private String fee = "0";

	private String memo = "";

	private String node = "";

	private String answer = "";

	private String sentAmount = "";

	private String sentFee = "";

	private String sentTo = "";

	private String whereItWaits = "";

	private String nonce = "";

	private String waiting = "";

	private boolean detailsShown;

	private String resultText = " ";

	public String getChainFile()
	{
		return chainFile;
	}

	public void setChainFile(String chainFile)
	{
		this.chainFile = chainFile;
	}

	public String getWalletFile()
	{
		return walletFile;
	}

	public void setWalletFile(String walletFile)
	{
		this.walletFile = walletFile;
	}


	public SignatureSuite getSuite()
	{
		return suite;
	}

	public void setSuite(SignatureSuite suite)
	{
		this.suite = suite;
	}

	/**
	 * @return the saved recipient whose address the recipient is, {@link Contact#NOBODY} when it is
	 *         none of those the window offers
	 */
	Contact getContact()
	{
		return contact;
	}

	void setContact(final Contact contact)
	{
		this.contact = contact;
	}

	public String getRecipient()
	{
		return recipient;
	}

	public void setRecipient(String recipient)
	{
		this.recipient = recipient;
	}

	public String getAmount()
	{
		return amount;
	}

	public void setAmount(String amount)
	{
		this.amount = amount;
	}

	public String getFee()
	{
		return fee;
	}

	public void setFee(String fee)
	{
		this.fee = fee;
	}

	public String getMemo()
	{
		return memo;
	}

	public void setMemo(String memo)
	{
		this.memo = memo;
	}

	public String getNode()
	{
		return node;
	}

	public void setNode(String node)
	{
		this.node = node;
	}

	/** Empties every value of the answer, so a failure leaves nothing of an earlier one */
	public void clearAnswer()
	{
		answer = "";
		sentAmount = "";
		sentFee = "";
		sentTo = "";
		whereItWaits = "";
		nonce = "";
		waiting = "";
	}

	public String getAnswer()
	{
		return answer;
	}

	public void setAnswer(String answer)
	{
		this.answer = answer;
	}

	public String getSentAmount()
	{
		return sentAmount;
	}

	public void setSentAmount(String sentAmount)
	{
		this.sentAmount = sentAmount;
	}

	public String getSentFee()
	{
		return sentFee;
	}

	public void setSentFee(String sentFee)
	{
		this.sentFee = sentFee;
	}

	public String getSentTo()
	{
		return sentTo;
	}

	public void setSentTo(String sentTo)
	{
		this.sentTo = sentTo;
	}

	public String getWhereItWaits()
	{
		return whereItWaits;
	}

	public void setWhereItWaits(String whereItWaits)
	{
		this.whereItWaits = whereItWaits;
	}

	public String getNonce()
	{
		return nonce;
	}

	public void setNonce(String nonce)
	{
		this.nonce = nonce;
	}

	public String getWaiting()
	{
		return waiting;
	}

	public void setWaiting(String waiting)
	{
		this.waiting = waiting;
	}

	public boolean isDetailsShown()
	{
		return detailsShown;
	}

	public void setDetailsShown(boolean detailsShown)
	{
		this.detailsShown = detailsShown;
	}

	public String getResultText()
	{
		return resultText;
	}

	public void setResultText(String resultText)
	{
		this.resultText = resultText;
	}
}
