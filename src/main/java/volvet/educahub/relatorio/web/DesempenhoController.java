package volvet.educahub.relatorio.web;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.relatorio.DesempenhoService;
import volvet.educahub.relatorio.DesempenhoService.Coluna;
import volvet.educahub.relatorio.DesempenhoService.Linha;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Relatório de desempenho da turma, na tela e em CSV (abre no Excel). Só a equipe da turma. */
@Controller
@RequiredArgsConstructor
public class DesempenhoController {

	static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(FUSO);

	private final DesempenhoService desempenho;
	private final TurmaService turmas;

	@GetMapping("/professor/turmas/{id}/desempenho")
	public String exibir(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu, Model model) {
		model.addAttribute("turma", turmas.daEquipe(id, eu.getId()));
		model.addAttribute("relatorio", desempenho.daTurma(id));
		model.addAttribute("fuso", FUSO);
		return "professor/desempenho";
	}

	@GetMapping("/professor/turmas/{id}/desempenho.csv")
	public ResponseEntity<byte[]> csv(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		var r = desempenho.daTurma(id);
		StringBuilder csv = new StringBuilder("﻿");
		csv.append("Aluno;E-mail;Situação");
		for (Coluna c : r.simulados()) {
			csv.append(';').append(celula(c.titulo()));
		}
		csv.append(";Simulados Feitos;Média;Participações no Fórum;Último Acesso\r\n");
		for (Linha l : r.alunos()) {
			csv.append(celula(l.nome())).append(';').append(celula(l.email())).append(';').append(l.getRotuloSituacao());
			for (Coluna c : r.simulados()) {
				csv.append(';').append(nota(l.notas().get(c.simuladoId())));
			}
			csv.append(';').append(l.feitos()).append(';').append(nota(l.media())).append(';').append(l.participacoes())
					.append(';').append(l.ultimoAcesso() == null ? "" : DATA.format(l.ultimoAcesso())).append("\r\n");
		}
		String arquivo = "desempenho-" + turma.getNome().replaceAll("[^\\p{L}\\p{N}]+", "-").toLowerCase() + ".csv";
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(arquivo, StandardCharsets.UTF_8).build().toString())
				.body(csv.toString().getBytes(StandardCharsets.UTF_8));
	}

	private static String nota(BigDecimal valor) {
		return valor == null ? "" : valor.toPlainString().replace('.', ',');
	}

	/** Aspas para ";" e quebras; prefixo para não virar fórmula na planilha. */
	static String celula(String valor) {
		if (valor == null) {
			return "";
		}
		String v = valor;
		if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
			v = "'" + v;
		}
		if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
			v = "\"" + v.replace("\"", "\"\"") + "\"";
		}
		return v;
	}
}
