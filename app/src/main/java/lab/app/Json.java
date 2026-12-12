package lab.app;

import java.lang.reflect.RecordComponent;
import java.util.StringJoiner;

/** Serializador pequeno e de saída apenas. A API não aceita objetos JSON arbitrários. */
final class Json {
    private Json() {}

    static String escrever(Object valor) {
        if (valor == null) return "null";
        if (valor instanceof String s) return texto(s);
        if (valor instanceof Enum<?> e) return texto(e.name());
        if (valor instanceof Number || valor instanceof Boolean) return valor.toString();
        if (valor instanceof Iterable<?> lista) {
            StringJoiner itens = new StringJoiner(",", "[", "]");
            for (Object item : lista) itens.add(escrever(item));
            return itens.toString();
        }
        if (valor instanceof Record registro) {
            StringJoiner campos = new StringJoiner(",", "{", "}");
            for (RecordComponent campo : registro.getClass().getRecordComponents()) {
                try {
                    campos.add(texto(campo.getName()) + ":" + escrever(campo.getAccessor().invoke(registro)));
                } catch (ReflectiveOperationException erro) {
                    throw new IllegalStateException("Erro ao serializar registro", erro);
                }
            }
            return campos.toString();
        }
        throw new IllegalArgumentException("Tipo não suportado pelo JSON do laboratório");
    }

    private static String texto(String s) {
        StringBuilder resultado = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> resultado.append("\\\"");
                case '\\' -> resultado.append("\\\\");
                default -> {
                    if (c < 32) resultado.append(String.format("\\u%04x", (int) c));
                    else resultado.append(c);
                }
            }
        }
        return resultado.append('"').toString();
    }
}
