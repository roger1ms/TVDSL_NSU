# Грамматика реализованного подмножества Funny

Исходная грамматика содержала левую рекурсию, LL(1)-парсер на каждом шаге спускался в левую часть без остановки. Также у операций не было приоритета, из-за чего, например, `+` и `*` были равного приоритета.
Для устранения этих проблем произвелись следующие преобразования:

1. **Устранение левой рекурсии** для бинарных операторов (по правилу `A -> A a | b` => `A -> b A'`, `A' -> a A' | ε`).
2. **Введение уровней приоритета**: выражения разбиты на уровни, например: вместо `expr -> expr "+" expr` будет `addExpr -> mulExpr "+" mulExpr`
3. **Левая факторизация** для `IDENT` (чтобы отличить вызов функции от доступа к массиву и обычной переменной).
4. **Обработка ассоциативности**: `+`, `-`, `*`, `/` - левоассоциативны (реализованы через циклы `while`), импликация `->` - правоассоциативна (реализована через рекурсию).

Парсер — рекурсивный спуск над финальной грамматикой ниже, без пробного разбора и
отката. Скобка `(` имеет единственную продукцию в `atom`: внутри разбирается
выражение, условие или (в контрактах) предикат в зависимости от контекста, поэтому
дополнительное «угадывание» содержимого скобок не требуется. Неоднозначный `else`
относится к ближайшему `if`.

### Финальная грамматика

```ebnf
(* Программа и функции *)
program     = { function | formula } ;
formula     = IDENT "(" paramList ")" "=>" predicate ;
function    = IDENT "(" paramList ")"
              [ "requires" predicate ]
              "returns" returnList
              [ "ensures" predicate ]
              [ "uses" localVarList ]
              statement ;
paramList   = [ param { "," param } ] ;
param       = IDENT ":" type ;
returnList  = param { "," param } ;
localVarList= localVar { "," localVar } ;
localVar    = IDENT [ ":" type ] ;
type        = IDENT [ "[" "]" ] ; ("int" или "int[]")

(* Операторы *)
statement   = block | ifStmt | whileStmt | assertStmt | assumeStmt | assign ;
block       = "{" { statement } "}" ;
ifStmt      = "if" "(" condition ")" statement [ "else" statement ] ;
whileStmt   = "while" "(" condition ")" [ "invariant" predicate ] statement ;
assertStmt  = "assert" predicate ";" ;
assumeStmt  = "assume" predicate ";" ;
assign      = IDENT [ "[" expr(cond) "]" ] "=" expr(cond) ";"
            | IDENT "," IDENT { "," IDENT } "=" IDENT "(" args(cond) ")" ";" ;

(* Выражения *)
expr(f)     = addExpr(f) ;
args(f)     = [ expr(f) { "," expr(f) } ] ;
addExpr(f)  = mulExpr(f) { ("+" | "-") mulExpr(f) } ;
mulExpr(f)  = atom(f) { ("*" | "/") atom(f) } ;
atom(f)     = INT
            | IDENT [ "(" args(f) ")" | "[" expr(f) "]" ]
            | "length" "(" args(f) ")"
            | "-" atom(f)
            | "(" expr(f) ")" | "(" predicate ")" ;
atom(cond)  = INT
            | IDENT [ "(" args(cond) ")" | "[" expr(cond) "]" ]
            | "length" "(" args(cond) ")"
            | "-" atom(cond)
            | "(" condition ")" ;          ← cond → condition

atom(pred)  = INT
            | IDENT [ "(" args(pred) ")" | "[" expr(pred) "]" ]
            | "length" "(" args(pred) ")"
            | "-" atom(pred)
            | "(" predicate ")" ; 
            
(* Условия *)
condition   = impl ;
impl        = orExpr [ "->" impl ] ;
orExpr      = andExpr { "or" andExpr } ;
andExpr     = notExpr { "and" notExpr } ;
notExpr     = "not" notExpr | primary ;
primary     = "true" | "false" | comparison(cond);
comparison(f) = expr(f) [ ("==" | "!=" | "<" | ">" | "<=" | ">=") expr(f) ] ;

(* Предикаты *)
predicate   = predImpl ;
predImpl    = predOr [ "->" predImpl ] ;
predOr      = predAnd { "or" predAnd } ;
predAnd     = predNot { "and" predNot } ;
predNot     = "not" predNot | predPrimary ;
predPrimary = quantifier | formulaRef
            | "true" | "false" | comparison(pred) ;
quantifier  = ("forall" | "exists") "(" param "|" predicate ")" ;
formulaRef  = IDENT "(" args(pred) ")" ;
```
