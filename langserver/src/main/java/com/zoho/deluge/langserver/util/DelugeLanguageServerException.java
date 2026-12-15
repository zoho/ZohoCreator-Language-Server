package com.zoho.deluge.langserver.util;

public class DelugeLanguageServerException extends Exception{

	private static final long serialVersionUID = 4046677039908080141L;

	public enum RPC_ERROR
	{
		FILE_LIMIT("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"file limit reached to 5\"}"),
		CHARACTER_LIMIT("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"character limit reached to 2MB\"}"),
		SESSION_EXIST("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"Session Exist\"}"),
		INTERNAL_EXCEPTION("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"Internal Exception\"}"),
		RPC_MESSAGE_LIMIT_REACH("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"RPC Message Size Limit Reached\"}"),
		CROSS_ORIGIN_REQUEST("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"Cross Origin Request\"}"),
		INVALID_USER("{\"jsonrpc\": \"2.0\",\"method\": \"window/close\",\"params\": \"Invalid Users\"}");
		private final String rpcMessage;

		RPC_ERROR(String rpcMessage)
		{
			this.rpcMessage = rpcMessage;
		}
		public String getMessage()
		{
			return rpcMessage;
		}
	}

	private final RPC_ERROR rpcError;

	public DelugeLanguageServerException(RPC_ERROR rpcError)
	{
		super();
		this.rpcError = rpcError;
	}

	@Override
	public String getMessage()
	{
		return rpcError.getMessage();
	}

}
