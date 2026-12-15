package com.zoho.deluge.v1.generator.antlr4.grammar.error;

public class DelugeSyntaxError extends RuntimeException
{
	public static final String ERROR_LOG_FORMAT="Position::%d:%d\nMessage::%s";

    public int getStartLine() {
        return startLine;
    }

    public int getStartPositionInLine() {
        return startPositionInLine;
    }

    public int getEndLine() {
        return endLine;
    }

    public int getEndPositionInLine() {
        return endPositionInLine;
    }

   private int startLine;
	private int startPositionInLine;
    private int endLine;
    private int endPositionInLine;

    public void setErrorReference(DelugeRecognitionException.ErrorReference errorReference) {
        this.errorReference = errorReference;
    }

    private DelugeRecognitionException.ErrorReference errorReference = DelugeRecognitionException.ErrorReference.GENERIC;
	public DelugeSyntaxError(String message,int startline,int startPositionInLine,int endLine,int endPositionInLine)
	{
		super(message,null);
		this.startLine=startline;
		this.startPositionInLine=startPositionInLine;
        this.endLine=endLine;
        this.endPositionInLine=endPositionInLine;
	}
    public DelugeRecognitionException.ErrorReference  getErrorReference(){
        return this.errorReference;
    }

	public int getLine()
	{
		return this.startLine;
	}

	@Override
	public String getMessage()
	{
		return super.getMessage();
	}
	@Override
	public boolean equals(Object obj)
	{
		return obj==this
				|| (obj!=null
					&&obj.getClass()==this.getClass()
					&& this.startLine==((DelugeSyntaxError)obj).startLine
					&& this.startPositionInLine==((DelugeSyntaxError)obj).startPositionInLine
                    && this.endLine==((DelugeSyntaxError)obj).endLine
                    && this.endPositionInLine ==((DelugeSyntaxError)obj).startPositionInLine);
	}
	@Override
	public int hashCode()
	{
		return super.hashCode();
	}
	@Override
	public String toString()
	{
		return String.format(ERROR_LOG_FORMAT, startLine, startPositionInLine,getMessage());
	}
}
