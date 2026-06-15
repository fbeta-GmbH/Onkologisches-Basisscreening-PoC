package de.fbeta.oncology.mapper;

import de.fbeta.oncology.dto.QuestionnaireDto;
import de.fbeta.oncology.dto.QuestionnaireItemDto;
import de.fbeta.oncology.fhir.FhirService;
import org.hl7.fhir.r4.model.Questionnaire;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class QuestionnaireDtoMapper {
  public QuestionnaireDto toDto(Questionnaire q) {
    List<QuestionnaireItemDto> items = new ArrayList<>();
    for (Questionnaire.QuestionnaireItemComponent item : q.getItem()) {
      Integer min = null;
      Integer max = null;
      if (("pain-level".equals(item.getLinkId()) || "fatigue-level".equals(item.getLinkId())) && item.getType() == Questionnaire.QuestionnaireItemType.INTEGER) {
        min = 0;
        max = 10;
      }
      items.add(new QuestionnaireItemDto(item.getLinkId(), item.getText(), item.getType().toCode(), item.getRequired(), min, max));
    }
    return new QuestionnaireDto(FhirService.toReference(q), q.getTitle(), q.getVersion(), items);
  }
}
