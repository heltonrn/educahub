package volvet.educahub.identidade.convite;

/**
 * Publicado (de forma síncrona, na mesma transação) quando um convite de aluno é aceito. O módulo
 * de turmas transforma isso em solicitação de matrícula; se ele recusar, o aceite inteiro é desfeito.
 */
public record ConviteAlunoAceito(Long turmaId, Long usuarioId, OrigemIngresso origem) {
}
