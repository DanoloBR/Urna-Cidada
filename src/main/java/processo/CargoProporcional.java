package processo;

public final class CargoProporcional extends Cargo {

    public CargoProporcional(String nome, int digito) {
        super(nome, digito);
    }

    @Override
    public String getTipoCargo() {
        return "Proporcional";
    }
}
