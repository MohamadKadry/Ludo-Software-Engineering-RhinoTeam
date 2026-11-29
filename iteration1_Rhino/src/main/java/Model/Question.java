package Model;
import java.util.*;
public record Question(String id,Difficulty difficulty,String prompt,List<String> options,int correctIndex){
 public Question { Objects.requireNonNull(difficulty); options=List.copyOf(options); if(id==null||id.isBlank()||prompt==null||prompt.isBlank()||options.size()!=4||options.stream().anyMatch(String::isBlank)||new HashSet<>(options).size()!=4||correctIndex<0||correctIndex>=4)throw new IllegalArgumentException("Invalid question"); }
 public boolean isCorrect(int answer){if(answer<0||answer>=4)throw new IllegalArgumentException("Invalid answer");return answer==correctIndex;}
}
