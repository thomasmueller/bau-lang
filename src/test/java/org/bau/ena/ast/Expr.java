package org.bau.ena.ast;

public sealed interface Expr extends Node permits Expr.Literal, Expr.Variable, Expr.Binary, Expr.Unary, Expr.Call,
        Expr.Member, Expr.Index, Expr.NewArray, Expr.Paren {
    public record Literal(Object value, int line, int column) implements Expr {
    }

    public record Variable(String name, int line, int column) implements Expr {
    }

    public record Binary(Expr left, String op, Expr right, int line, int column) implements Expr {
    }

    public record Unary(String op, Expr expr, int line, int column) implements Expr {
    }

    public record Call(Expr target, Expr[] args, int line, int column) implements Expr {
    }

    public record Member(Expr target, String name, int line, int column) implements Expr {
    }

    public record Index(Expr target, Expr index, int line, int column) implements Expr {
    }

    public record NewArray(String baseType, Expr length, int line, int column) implements Expr {
    }

    public record Paren(Expr inner, int line, int column) implements Expr {
    }
}
