/**
 * [BoxLang]
 *
 * Copyright [2023] [Ortus Solutions, Corp]
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ortus.boxlang.modules.compat.bifs.query;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ortus.boxlang.modules.compat.BaseIntegrationTest;
import ortus.boxlang.modules.compat.util.KeyDictionary;
import ortus.boxlang.runtime.modules.BoxModuleConfig;
import ortus.boxlang.runtime.scopes.Key;
import ortus.boxlang.runtime.types.IStruct;
import ortus.boxlang.runtime.types.Query;

/**
 * Tests the {@code upperCaseColumnNamesInStructForJDBCQueries} flag pushed into the core by
 * {@code ModuleConfig.configureQueryRepresentation()}.
 *
 * Adobe upper cases column names when converting a query row to a struct, but ONLY for queries
 * populated from JDBC. The module turns the core flag on for Adobe and off for Lucee. Since this
 * module ships no JDBC drivers, {@code Query.setFromJDBC( true )} is used to fake a
 * JDBC-populated query so the row-to-struct behavior can be exercised against {@code queryNew()}
 * data.
 *
 * These tests exercise every combination of engine (lucee/adobe) and JDBC source (true/false) by
 * re-invoking {@code configureQueryRepresentation()} directly, mirroring the pattern used by
 * {@code QueryRepresentBitAsBooleanTest} and {@code JSONDeserializeTest}.
 */
public class QueryStructColumnCaseTest extends BaseIntegrationTest {

	private static final Key	ENGINE			= Key.of( "engine" );
	private static final Key	IS_ADOBE		= KeyDictionary.isAdobe;
	private static final Key	IS_LUCEE		= KeyDictionary.isLucee;
	private static final Key	MODULE_CONFIG	= Key.of( "moduleConfig" );

	@DisplayName( "Lucee: JDBC query row structs keep the column name case" )
	@Test
	public void testLuceeJdbcQueryKeepsColumnCase() {
		assertRowKeys( "lucee", true, "camelCase", "lowercase", "UPPERCASE" );
	}

	@DisplayName( "Adobe: JDBC query row structs upper case the column names" )
	@Test
	public void testAdobeJdbcQueryUppercasesColumnNames() {
		assertRowKeys( "adobe", true, "CAMELCASE", "LOWERCASE", "UPPERCASE" );
	}

	@DisplayName( "Lucee: non-JDBC query row structs keep the column name case" )
	@Test
	public void testLuceeNonJdbcQueryKeepsColumnCase() {
		assertRowKeys( "lucee", false, "camelCase", "lowercase", "UPPERCASE" );
	}

	@DisplayName( "Adobe: non-JDBC query row structs keep the column name case" )
	@Test
	public void testAdobeNonJdbcQueryKeepsColumnCase() {
		assertRowKeys( "adobe", false, "camelCase", "lowercase", "UPPERCASE" );
	}

	/**
	 * Configure the given engine, assert the core flag matches it, then build a query with mixed
	 * case column names, flag it as (or not as) a JDBC query, and verify the keys of the struct
	 * produced when iterating the query rows.
	 *
	 * @param engine       The engine to set ("lucee" or "adobe").
	 * @param fromJDBC     Whether the query should be marked as coming from JDBC.
	 * @param expectedKeys The expected row struct keys, in column order.
	 */
	private void assertRowKeys( String engine, boolean fromJDBC, String... expectedKeys ) {
		var previousEngine = moduleRecord.settings.getAsString( ENGINE );
		try {
			configureQueryRepresentation( engine );
			// Only Adobe turns this behavior on
			assertThat( Query.upperCaseColumnNamesInStructForJDBCQueries ).isEqualTo( engine.equals( "adobe" ) );

			runtime.executeSource(
			    """
			    q = queryNew( "camelCase,lowercase,UPPERCASE", "varchar,varchar,varchar", [ [ "a", "b", "c" ] ] );
			    row = {};
			    """,
			    context );

			// Fake a JDBC-populated query so no JDBC driver is required
			variables.getAsQuery( Key.of( "q" ) ).setFromJDBC( fromJDBC );

			runtime.executeSource(
			    """
			    for( rowData in q ) {
			    	row = rowData;
			    }
			    """,
			    context );

			IStruct row = ( IStruct ) variables.get( Key.of( "row" ) );
			assertThat( row.keySet().stream().map( Key::getName ).toList() )
			    .containsExactlyElementsIn( List.of( expectedKeys ) )
			    .inOrder();
		} finally {
			configureQueryRepresentation( previousEngine );
		}
	}

	/**
	 * Toggle the module's engine settings and re-invoke the module's
	 * {@code configureQueryRepresentation()} method so the core flag is re-resolved.
	 *
	 * @param engine The engine to set ("lucee" or "adobe").
	 */
	private void configureQueryRepresentation( String engine ) {
		var settings = moduleRecord.settings;
		settings.put( ENGINE, engine );
		settings.put( IS_ADOBE, engine.equals( "adobe" ) );
		settings.put( IS_LUCEE, engine.equals( "lucee" ) );
		var moduleConfig = ( ( BoxModuleConfig ) moduleRecord.moduleConfig ).getBxClass();
		variables.put( MODULE_CONFIG, moduleConfig );
		runtime.executeSource( "moduleConfig.configureQueryRepresentation();", context );
	}

}
