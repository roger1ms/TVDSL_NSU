package semantic;

public class Symbol {
    public String name;
    public Type type;
    public final boolean readOnly;

    public Symbol(String name, Type type) {
        this(name, type, false);
    }

    public Symbol(String name, Type type, boolean readOnly) {
        this.name = name;
        this.type = type;
        this.readOnly = readOnly;
    }

    @Override
    public String toString() {
        return name + " : " + type;
    }
}
