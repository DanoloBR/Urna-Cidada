package processo;

public final class CargoMajoritario extends Cargo {

    public CargoMajoritario(String nome, int digito) {
        super(nome, digito);
    }

    @Override
    public String getTipoCargo() {
        return "Majoritário";
    }
}
