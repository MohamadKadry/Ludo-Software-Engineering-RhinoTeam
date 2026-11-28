package Model;
import java.util.*;import java.io.*;import java.nio.charset.StandardCharsets;
public final class QuestionBank {
 private final List<Question> questions;
 public QuestionBank(List<Question> questions){this.questions=List.copyOf(questions);var ids=new HashSet<String>();for(var q:questions)if(!ids.add(q.id()))throw new IllegalArgumentException("Duplicate question ID");for(var d:Difficulty.values())if(questions.stream().filter(q->q.difficulty()==d).count()<10)throw new IllegalArgumentException("At least ten questions per difficulty required");}
 public List<Question> questions(){return questions;}
 public static QuestionBank loadDefault() throws IOException {try(var in=QuestionBank.class.getResourceAsStream("/data/questions.tsv")){if(in==null)throw new FileNotFoundException("questions.tsv");return load(in);}}
 public static QuestionBank load(InputStream in) throws IOException {var qs=new ArrayList<Question>();try(var r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null){if(line.isBlank())continue;String[] f=line.split("\t",-1);if(f.length!=8)throw new IllegalArgumentException("Invalid question row");qs.add(new Question(f[0],Difficulty.valueOf(f[1]),f[2],List.of(f[3],f[4],f[5],f[6]),Integer.parseInt(f[7])));}}return new QuestionBank(qs);}
}
