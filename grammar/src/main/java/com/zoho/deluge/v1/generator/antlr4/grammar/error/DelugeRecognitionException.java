package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Lexer;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import org.antlr.v4.runtime.RecognitionException;

public class DelugeRecognitionException extends RecognitionException {
    public enum ErrorReference
    {
        INVOKE_URL(DelugeV1Lexer.INVOKEURL,"https://www.zoho.com/deluge/help/webhook/invokeurl-api-task.html"),
        INVOKE_API(DelugeV1Lexer.INVOKEAPI,"https://www.zoho.com/deluge/help/webhook/invokeapitask.html"),
        SENDMAIL(DelugeV1Lexer.SENDSMS,"https://www.zoho.com/deluge/help/misc-statements/send-mail.html"),
        GENERIC(DelugeV1Parser.FUNCTION,"https://www.zoho.com/deluge/help/");

        int errorCode;

        public String getReferenceLink() {
            return referenceLink;
        }

        String referenceLink;

        ErrorReference(int errorCode, String referenceLink)
        {
           this.errorCode = errorCode;
           this.referenceLink = referenceLink;
        }
    }

    public ErrorReference getErrorReference() {
        return errorReference;
    }

    private ErrorReference errorReference=ErrorReference.GENERIC;
    public DelugeRecognitionException()
    {
       super(null,null,null);
    }
    public DelugeRecognitionException(ErrorReference errorReference) {
        super(null, null, null);
        this.errorReference = errorReference;
    }
    public DelugeRecognitionException(int errorCode){
        super(null,null,null);
    }

}
