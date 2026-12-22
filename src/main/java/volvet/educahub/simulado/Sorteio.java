package volvet.educahub.simulado;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Escolhe as questões de uma tentativa a partir das regras do simulado, sem repetir questão.
 * Itens com menos opções são atendidos primeiro; se o acaso deixar um item sem questão, tenta de novo.
 */
@Component
@RequiredArgsConstructor
class Sorteio {

	private static final int TENTATIVAS = 30;

	private final QuestaoService questoes;

	/** Questões disponíveis para cada item da regra (mesma ordem das regras). */
	Map<ItemRegra, List<Questao>> opcoes(Long professorId, List<ItemRegra> regras, boolean incluirGeral) {
		Map<ItemRegra, List<Questao>> mapa = new LinkedHashMap<>();
		for (ItemRegra item : regras) {
			mapa.put(item, questoes.disponiveis(professorId, item.getCategoriaId(), item.getDificuldade(), incluirGeral));
		}
		return mapa;
	}

	/** Sorteia; devolve null se não houver questões suficientes para todos os itens ao mesmo tempo. */
	List<Questao> sortear(Long professorId, List<ItemRegra> regras, boolean incluirGeral, Random acaso) {
		Map<ItemRegra, List<Questao>> opcoes = opcoes(professorId, regras, incluirGeral);
		List<ItemRegra> ordem = new ArrayList<>(regras);
		ordem.sort(Comparator.comparingInt(i -> opcoes.get(i).size()));
		for (int t = 0; t < TENTATIVAS; t++) {
			List<Questao> escolhidas = tentar(ordem, opcoes, acaso);
			if (escolhidas != null) {
				return escolhidas;
			}
		}
		return null;
	}

	private static List<Questao> tentar(List<ItemRegra> ordem, Map<ItemRegra, List<Questao>> opcoes, Random acaso) {
		Set<Long> usadas = new HashSet<>();
		List<Questao> escolhidas = new ArrayList<>();
		for (ItemRegra item : ordem) {
			List<Questao> livres = new ArrayList<>(opcoes.get(item).stream().filter(q -> !usadas.contains(q.getId())).toList());
			if (livres.size() < item.getQuantidade()) {
				return null;
			}
			Collections.shuffle(livres, acaso);
			for (Questao q : livres.subList(0, item.getQuantidade())) {
				usadas.add(q.getId());
				escolhidas.add(q);
			}
		}
		return escolhidas;
	}
}
