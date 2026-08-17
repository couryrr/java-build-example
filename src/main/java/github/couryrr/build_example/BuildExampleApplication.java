package github.couryrr.build_example;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.env.Environment;

@SpringBootApplication
public class BuildExampleApplication {

	private static final Logger log = LoggerFactory.getLogger(BuildExampleApplication.class);
	@Autowired
	Environment env;


	public static void main(String[] args) {
		SpringApplication.run(BuildExampleApplication.class, args);
	}

}
