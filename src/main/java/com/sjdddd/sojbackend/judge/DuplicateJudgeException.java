package com.sjdddd.sojbackend.judge;
/** A terminal submission or a worker fenced out by another owner needs no further writes. */
public class DuplicateJudgeException extends RuntimeException {
 public DuplicateJudgeException() { super("提交正在执行或已终结"); }
}
